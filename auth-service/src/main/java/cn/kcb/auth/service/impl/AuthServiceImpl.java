package cn.kcb.auth.service.impl;

import cn.kcb.auth.dto.ProfileResponse;
import cn.kcb.auth.dto.TokensResponse;
import cn.kcb.auth.entity.Account;
import cn.kcb.auth.entity.LoginSession;
import cn.kcb.auth.mapper.AccountMapper;
import cn.kcb.auth.mapper.LoginAuditMapper;
import cn.kcb.auth.mapper.LoginSessionMapper;
import cn.kcb.auth.service.AuthService;
import cn.kcb.auth.service.LoginGuardService;
import cn.kcb.common.api.AuthUser;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthServiceImpl implements AuthService {
    private final AccountMapper accounts;
    private final LoginSessionMapper sessions;
    private final LoginAuditMapper audits;
    private final BCryptPasswordEncoder encoder;
    private final LoginGuardService guard;
    private final byte[] key;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    public AuthServiceImpl(AccountMapper accounts, LoginSessionMapper sessions, LoginAuditMapper audits,
                           BCryptPasswordEncoder encoder, LoginGuardService guard,
                           @Value("${kcb.jwt-key}") String encodedKey) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.audits = audits;
        this.encoder = encoder;
        this.guard = guard;
        this.key = Base64.getDecoder().decode(encodedKey);
        if (key.length < 32) {
            throw new IllegalArgumentException("JWT 密钥至少需要 32 字节");
        }
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    @Override
    public TokensResponse login(String name, String password, String source) {
        String login = name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
        if (login.length() > 64) {
            throw denied();
        }
        guard.check(login, source);
        Account account = accounts.byLogin(login);
        boolean matches = password != null && password.getBytes(StandardCharsets.UTF_8).length <= 72
                && encoder.matches(password, account == null ? dummyHash : account.getPasswordHash());
        if (!matches || account == null) {
            guard.failed(login, source);
            throw denied();
        }
        if (Boolean.TRUE.equals(account.getDisabled())) {
            audits.audit(login, source, "disabled");
            throw denied();
        }
        String id = UUID.randomUUID().toString();
        TokensResponse result = issue(id, account.getId());
        sessions.open(id, account.getId(), digest(result.refreshToken()));
        audits.audit(login, source, "success");
        return result;
    }

    @Override
    @Transactional
    public TokensResponse refresh(String refresh) {
        LoginSession session = sessions.lock(digest(refresh));
        if (session == null) {
            throw denied();
        }
        TokensResponse next = issue(session.getId(), session.getOwner());
        sessions.rotate(session.getId(), digest(next.refreshToken()));
        return next;
    }

    @Override
    public void logout(String refresh) {
        sessions.close(digest(refresh));
    }

    @Override
    public long owner(String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            throw denied();
        }
        try {
            SignedJWT token = SignedJWT.parse(header.substring(7));
            if (!JWSAlgorithm.HS256.equals(token.getHeader().getAlgorithm())
                    || !token.verify(new MACVerifier(key))) {
                throw denied();
            }
            JWTClaimsSet claims = token.getJWTClaimsSet();
            if (!"kcb-auth".equals(claims.getIssuer())
                    || !claims.getExpirationTime().after(new Date())) {
                throw denied();
            }
            long owner = Long.parseLong(claims.getSubject());
            if (sessions.active(claims.getJWTID(), owner) == 0) {
                throw denied();
            }
            return owner;
        } catch (java.text.ParseException | JOSEException | NumberFormatException e) {
            throw denied();
        }
    }

    @Override
    public ProfileResponse me(String authorization) {
        Account account = account(owner(authorization));
        return new ProfileResponse(account.getId(), account.getLogin(), account.getDisplayName(),
                administrator(account));
    }

    @Override
    public AuthUser user(String authorization) {
        Account account = account(owner(authorization));
        return new AuthUser(account.getId(), account.getLogin(), account.getDisplayName(),
                administrator(account));
    }

    private Account account(long id) {
        Account account = accounts.selectById(id);
        if (account == null || Boolean.TRUE.equals(account.getDisabled())) {
            throw denied();
        }
        return account;
    }

    private boolean administrator(Account account) {
        return Boolean.TRUE.equals(account.getAdministrator());
    }

    private TokensResponse issue(String id, long owner) {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("kcb-auth")
                .subject(Long.toString(owner))
                .jwtID(id)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(900)))
                .build();
        SignedJWT token = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        try {
            token.sign(new MACSigner(key));
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return new TokensResponse(token.serialize(),
                Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }

    private static String digest(String token) {
        if (token == null || token.length() != 43) {
            throw denied();
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ResponseStatusException denied() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号密码或凭据无效");
    }
}