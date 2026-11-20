package com.yunshu.zhixue.module.publicapi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.publicapi.entity.Question;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface QuestionMapper extends BaseMapper<Question> {

    @Select("SELECT COUNT(*) FROM questions WHERE stage_id = #{stageId} AND status = 'published'")
    Long countPublishedByStage(@Param("stageId") Long stageId);

    @Select("SELECT COUNT(*) FROM questions q JOIN stages s ON q.stage_id = s.id "
            + "WHERE s.subject_id = #{subjectId} AND q.status = 'published'")
    Long countPublishedBySubject(@Param("subjectId") Long subjectId);
}
