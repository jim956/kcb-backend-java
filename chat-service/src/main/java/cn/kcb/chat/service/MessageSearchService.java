package cn.kcb.chat.service;

import cn.kcb.common.api.SearchFilter;
import cn.kcb.common.api.SearchHit;
import java.util.List;

public interface MessageSearchService {
    List<SearchHit> search(long owner, SearchFilter filter);

    List<SearchHit> context(long owner, String source, String scope, long seq);
}