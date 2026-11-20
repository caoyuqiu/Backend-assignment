package com.yunshu.zhixue.module.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.admin.entity.PracticeSession;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface PracticeSessionMapper extends BaseMapper<PracticeSession> {

    /** 已作答题数：已交卷会话的作答数合计。 */
    @Select("SELECT COALESCE(SUM(answered_count), 0) FROM practice_sessions WHERE student_id = #{studentId}")
    Long sumAnsweredByStudent(@Param("studentId") Long studentId);
}
