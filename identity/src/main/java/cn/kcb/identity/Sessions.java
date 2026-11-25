package cn.kcb.identity;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jwt.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class Sessions {
    record Tokens(String accessToken,String refreshToken) {}
    private final Accounts accounts;
    private final BCryptPasswordEncoder encoder;
    private final LoginGuard guard;
    private final byte[] key;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    public Sessions(Accounts accounts, BCryptPasswordEncoder encoder, LoginGuard guard,
                    @Value("${kcb.jwt-key}") String encodedKey) {
        this.accounts=accounts;
        this.encoder=encoder;
        this.guard=guard;
        key=Base64.getDecoder().decode(encodedKey);
        if (key.length < 32) throw new IllegalArgumentException("JWT 密钥至少需要 32 字节");
        dummyHash=encoder.encode(UUID.randomUUID().toString());
    }

    Tokens login(String name,String password,String source) {
        String login = name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
        if (login.length()>64) throw denied();
        guard.check(login,source);
        var account = accounts.byLogin(login);
        boolean matches = password != null && password.getBytes(StandardCharsets.UTF_8).length <= 72
                && encoder.matches(password,account == null ? dummyHash : account.passwordHash());
        if (!matches || account == null) {
            guard.failed(login,source);
            throw denied();
        }
        String id=UUID.randomUUID().toString();
        Tokens result=issue(id,account.id());
        accounts.open(id,account.id(),digest(result.refreshToken()));
        accounts.audit(login,source,"success");
        return result;
    }

    @Transactional
    public Tokens refresh(String refresh) {
        var session=accounts.lock(digest(refresh));
        if (session == null) throw denied();
        var next=issue(session.id(),session.owner());
        accounts.rotate(session.id(),digest(next.refreshToken()));
        return next;
    }

    public void logout(String refresh) { accounts.close(digest(refresh)); }

    public long owner(String header) {
        if (header == null || !header.startsWith("Bearer ")) throw denied();
        try {
            var token=SignedJWT.parse(header.substring(7));
            if (!JWSAlgorithm.HS256.equals(token.getHeader().getAlgorithm()) ||
                    !token.verify(new MACVerifier(key))) throw denied();
            var claims=token.getJWTClaimsSet();
            if (!"kcb-identity".equals(claims.getIssuer()) ||
                    !claims.getExpirationTime().after(new Date())) throw denied();
            long owner=Long.parseLong(claims.getSubject());
            if (accounts.active(claims.getJWTID(),owner) == 0) throw denied();
            return owner;
        } catch (java.text.ParseException | JOSEException | NumberFormatException e) {
            throw denied();
        }
    }

    private Tokens issue(String id,long owner) {
        var now=Instant.now();
        var claims=new JWTClaimsSet.Builder().issuer("kcb-identity").subject(Long.toString(owner))
                .jwtID(id).issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(900))).build();
        var token=new SignedJWT(new JWSHeader(JWSAlgorithm.HS256),claims);
        try {
            token.sign(new MACSigner(key));
        } catch (JOSEException e) { throw new IllegalStateException(e); }
        byte[] bytes=new byte[32];
        random.nextBytes(bytes);
        return new Tokens(token.serialize(),Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }

    private static String digest(String token) {
        if (token == null || token.length()!=43) throw denied();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static ResponseStatusException denied() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"账号密码或凭据无效");
    }
}
