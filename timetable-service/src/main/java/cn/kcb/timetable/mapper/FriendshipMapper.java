package cn.kcb.timetable.mapper;

import cn.kcb.timetable.entity.FriendView;
import cn.kcb.timetable.entity.FriendshipEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.dao.DuplicateKeyException;

@Mapper
public interface FriendshipMapper extends BaseMapper<FriendshipEntity> {
    default List<FriendView> friends(long owner) {
        List<FriendshipEntity> rows = selectList(new LambdaQueryWrapper<FriendshipEntity>()
                .and(w -> w.eq(FriendshipEntity::getLowId, owner)
                        .or().eq(FriendshipEntity::getHighId, owner)));
        return rows.stream()
                .map(row -> {
                    FriendView view = new FriendView();
                    view.setOtherId(row.getLowId() == owner ? row.getHighId() : row.getLowId());
                    view.setAccepted(Boolean.TRUE.equals(row.getAccepted()));
                    view.setIncoming(!Objects.equals(row.getRequester(), owner));
                    return view;
                })
                .sorted(Comparator.comparing(FriendView::getAccepted, Comparator.reverseOrder())
                        .thenComparing(FriendView::getOtherId))
                .toList();
    }

    default int connected(long lo, long hi) {
        return selectCount(new LambdaQueryWrapper<FriendshipEntity>()
                .eq(FriendshipEntity::getLowId, lo)
                .eq(FriendshipEntity::getHighId, hi)
                .eq(FriendshipEntity::getAccepted, true)).intValue();
    }

    default int insertIgnore(long lo, long hi, long requester) {
        if (selectCount(new LambdaQueryWrapper<FriendshipEntity>()
                .eq(FriendshipEntity::getLowId, lo)
                .eq(FriendshipEntity::getHighId, hi)) > 0) {
            return 0;
        }
        FriendshipEntity row = new FriendshipEntity();
        row.setLowId(lo);
        row.setHighId(hi);
        row.setRequester(requester);
        row.setAccepted(false);
        try {
            insert(row);
        } catch (DuplicateKeyException ignored) {
            return 0;
        }
        return 1;
    }

    default int accept(long lo, long hi, long owner) {
        return update(null, new LambdaUpdateWrapper<FriendshipEntity>()
                .eq(FriendshipEntity::getLowId, lo)
                .eq(FriendshipEntity::getHighId, hi)
                .ne(FriendshipEntity::getRequester, owner)
                .set(FriendshipEntity::getAccepted, true));
    }
}