package cn.kcb.chat.service;

import cn.kcb.chat.entity.ArchiveMapping;
import cn.kcb.chat.entity.ArchivePreview;
import cn.kcb.chat.entity.ArchiveSummary;
import java.util.List;
import org.bson.Document;

public interface ArchiveService {
    Document owned(long owner, String id);

    ArchivePreview open(long owner, String authorization, String fileId) throws Exception;

    ArchivePreview parse(long owner, String id, ArchiveMapping mapping, boolean confirm) throws Exception;

    void delete(long owner, String id);

    List<ArchiveSummary> list(long owner);
}