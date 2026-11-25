package cn.kcb.identity;

import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface FileMapper {
    record Policy(String purpose,long maxBytes,String extensions,long version) {}
    record Stored(String id,String purpose,String name,long bytes,String mediaType) {}
    @Select("SELECT purpose,max_bytes,extensions,version FROM upload_policy WHERE purpose=#{purpose}")
    Policy policy(String purpose);

    @Select("SELECT purpose,max_bytes,extensions,version FROM upload_policy WHERE purpose=#{purpose} FOR SHARE")
    Policy lockPolicy(String purpose);

    @Insert("INSERT INTO private_file(id,owner,purpose,name,bytes,media_type) VALUES(#{file.id},#{owner},#{file.purpose},#{file.name},#{file.bytes},#{file.mediaType})")
    void insert(long owner,Stored file);

    @Select("SELECT id,purpose,name,bytes,media_type FROM private_file WHERE owner=#{owner} AND id=#{id}")
    Stored find(long owner,String id);

    @Select("SELECT id,purpose,name,bytes,media_type FROM private_file WHERE owner=#{owner} ORDER BY created_at DESC,id")
    List<Stored> list(long owner);
}
