package cn.kcb.assistant.mapper;

import cn.kcb.assistant.entity.AiBranchEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AiBranchMapper extends BaseMapper<AiBranchEntity> {
    @Select("SELECT b.id,b.room,b.head,b.running FROM ai_branch b "
            + "JOIN ai_room r ON r.id=b.room WHERE b.id=#{id} AND r.owner=#{owner}")
    AiBranchEntity get(@Param("owner") long owner, @Param("id") String id);

    @Select("SELECT b.id,b.room,b.head,b.running FROM ai_branch b "
            + "JOIN ai_room r ON r.id=b.room WHERE b.id=#{id} AND r.owner=#{owner} FOR UPDATE")
    AiBranchEntity getForUpdate(@Param("owner") long owner, @Param("id") String id);

    @Select("SELECT id,room,head,running FROM ai_branch WHERE room=#{room} ORDER BY id")
    List<AiBranchEntity> branches(@Param("room") String room);

    @Update("UPDATE ai_branch SET running=NULL WHERE running=#{run}")
    void clearRunning(@Param("run") String run);
}