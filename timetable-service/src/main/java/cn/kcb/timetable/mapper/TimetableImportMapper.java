package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.TimetableImportEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface TimetableImportMapper extends BaseMapper<TimetableImportEntity> {
    String COLUMNS = "id,owner,term_id,file_id,format,payload,state,draft,version,base_version,"
            + "error,confirm_key,inserted,dispatched";

    @Select("SELECT " + COLUMNS + " FROM timetable_import WHERE id=#{id} AND owner=#{owner}")
    TimetableImportEntity find(@Param("owner") long owner, @Param("id") String id);

    @Select("SELECT " + COLUMNS + " FROM timetable_import WHERE id=#{id} AND owner=#{owner} FOR UPDATE")
    TimetableImportEntity findForUpdate(@Param("owner") long owner, @Param("id") String id);

    @Select("SELECT " + COLUMNS + " FROM timetable_import WHERE id=#{id} AND state='queued' FOR UPDATE")
    TimetableImportEntity queued(@Param("id") String id);

    @Select("SELECT id FROM timetable_import WHERE owner=#{owner} ORDER BY id")
    List<String> history(@Param("owner") long owner);

    @Update("UPDATE timetable_import SET state='draft',draft=#{draft},version=version+1,error=NULL "
            + "WHERE id=#{id}")
    void parsed(@Param("id") String id, @Param("draft") String draft);

    @Update("UPDATE timetable_import SET draft=#{draft},version=version+1 WHERE id=#{id}")
    void redraft(@Param("id") String id, @Param("draft") String draft);

    @Update("UPDATE timetable_import SET state='confirmed',confirm_key=#{key},inserted=#{inserted},"
            + "payload=NULL,version=version+1 WHERE id=#{id}")
    void confirmed(@Param("id") String id, @Param("key") String key, @Param("inserted") int inserted);

    @Update("UPDATE timetable_import SET state='cancelled',payload=NULL,version=version+1 WHERE id=#{id}")
    void cancel(@Param("id") String id);

    @Update("UPDATE timetable_import SET state='queued',dispatched=NULL,error=NULL,version=version+1 "
            + "WHERE id=#{id}")
    void requeue(@Param("id") String id);

    @Update("UPDATE timetable_import SET state='failed',error=#{error},version=version+1 "
            + "WHERE id=#{id} AND state='queued'")
    void failed(@Param("id") String id, @Param("error") String error);

    @Select("SELECT id FROM timetable_import WHERE state='queued' AND "
            + "(dispatched IS NULL OR dispatched<CURRENT_TIMESTAMP-INTERVAL 2 MINUTE) LIMIT 16")
    List<String> due();

    @Update("UPDATE timetable_import SET dispatched=CURRENT_TIMESTAMP WHERE id=#{id} AND state='queued'")
    void dispatched(@Param("id") String id);

    @Select("SELECT id,owner,term_id,format,state,error,version,inserted FROM timetable_import "
            + "WHERE (#{state}='' OR state=#{state}) ORDER BY id LIMIT 100 OFFSET #{offset}")
    List<Map<String, Object>> tasks(@Param("state") String state, @Param("offset") int offset);

    @Update("UPDATE timetable_import SET state='queued',error=NULL,dispatched=NULL,version=version+1 "
            + "WHERE id=#{id} AND state='failed'")
    int retry(@Param("id") String id);
}