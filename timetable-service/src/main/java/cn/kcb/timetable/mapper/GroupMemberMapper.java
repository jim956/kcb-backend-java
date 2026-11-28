package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.GroupMemberEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.dao.DuplicateKeyException;

@Mapper
public interface GroupMemberMapper extends BaseMapper<GroupMemberEntity> {
    default int member(long group, long user) {
        return selectCount(new LambdaQueryWrapper<GroupMemberEntity>()
                .eq(GroupMemberEntity::getGroupId, group)
                .eq(GroupMemberEntity::getMember, user)
                .eq(GroupMemberEntity::getAccepted, true)).intValue();
    }

    default List<Long> members(long group) {
        return selectList(new LambdaQueryWrapper<GroupMemberEntity>()
                .select(GroupMemberEntity::getMember)
                .eq(GroupMemberEntity::getGroupId, group)
                .eq(GroupMemberEntity::getAccepted, true)
                .orderByAsc(GroupMemberEntity::getMember))
                .stream().map(GroupMemberEntity::getMember).toList();
    }

    default int insertIgnore(long group, long member) {
        if (selectCount(new LambdaQueryWrapper<GroupMemberEntity>()
                .eq(GroupMemberEntity::getGroupId, group)
                .eq(GroupMemberEntity::getMember, member)) > 0) {
            return 0;
        }
        GroupMemberEntity row = new GroupMemberEntity();
        row.setGroupId(group);
        row.setMember(member);
        row.setAccepted(false);
        try {
            insert(row);
        } catch (DuplicateKeyException ignored) {
            return 0;
        }
        return 1;
    }

    default void insertOwner(long group, long member) {
        GroupMemberEntity row = new GroupMemberEntity();
        row.setGroupId(group);
        row.setMember(member);
        row.setAccepted(true);
        insert(row);
    }

    default int accept(long group, long member) {
        return update(null, new LambdaUpdateWrapper<GroupMemberEntity>()
                .eq(GroupMemberEntity::getGroupId, group)
                .eq(GroupMemberEntity::getMember, member)
                .set(GroupMemberEntity::getAccepted, true));
    }

    default void delete(long group, long member) {
        delete(new LambdaQueryWrapper<GroupMemberEntity>()
                .eq(GroupMemberEntity::getGroupId, group)
                .eq(GroupMemberEntity::getMember, member));
    }
}