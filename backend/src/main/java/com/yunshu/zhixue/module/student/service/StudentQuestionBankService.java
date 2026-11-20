package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.QuestionOption;
import com.yunshu.zhixue.module.admin.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.Question;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.StageMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.module.publicapi.vo.SubjectVO;
import com.yunshu.zhixue.module.student.entity.StudentPracticedQuestion;
import com.yunshu.zhixue.module.student.mapper.StudentPracticedQuestionMapper;
import com.yunshu.zhixue.module.student.mapper.StudentQuestionBankMapper;
import com.yunshu.zhixue.module.student.vo.QuestionBankStageVO;
import com.yunshu.zhixue.module.student.vo.QuestionBankSubjectDetailVO;
import com.yunshu.zhixue.module.student.vo.QuestionBankSubjectVO;
import com.yunshu.zhixue.module.student.vo.StudentQuestionDetailVO;
import com.yunshu.zhixue.module.student.vo.StudentQuestionOptionVO;
import com.yunshu.zhixue.module.student.vo.StudentQuestionSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员题库中心（C04）：学科、阶段、题目列表与题目详情。
 */
@Service
@RequiredArgsConstructor
public class StudentQuestionBankService {

    private final SubjectMapper subjectMapper;
    private final StageMapper stageMapper;
    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper optionMapper;
    private final AbilityDimensionMapper dimensionMapper;
    private final StudentQuestionBankMapper questionBankMapper;
    private final StudentPracticedQuestionMapper practicedQuestionMapper;

    public List<QuestionBankSubjectVO> subjects(Long studentId) {
        return subjectMapper.selectList(new LambdaQueryWrapper<Subject>()
                        .orderByAsc(Subject::getSortOrder))
                .stream()
                .map(subject -> {
                    long published = nz(questionMapper.countPublishedBySubject(subject.getId()));
                    long practiced = nz(questionBankMapper.countPracticedBySubject(studentId, subject.getId()));
                    return new QuestionBankSubjectVO(
                            SubjectVO.from(subject),
                            published,
                            practiced,
                            percent(practiced, published)
                    );
                })
                .toList();
    }

    public QuestionBankSubjectDetailVO subjectDetail(Long studentId, Long subjectId) {
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new BizException(ErrorCode.SUBJECT_NOT_FOUND);
        }
        List<QuestionBankStageVO> stages = stageMapper.selectList(new LambdaQueryWrapper<Stage>()
                        .eq(Stage::getSubjectId, subjectId)
                        .orderByAsc(Stage::getSortOrder))
                .stream()
                .map(stage -> {
                    long published = nz(questionMapper.countPublishedByStage(stage.getId()));
                    long practiced = nz(questionBankMapper.countPracticedByStage(studentId, stage.getId()));
                    return new QuestionBankStageVO(
                            String.valueOf(stage.getId()),
                            String.valueOf(stage.getSubjectId()),
                            stage.getName(),
                            stage.getDescription(),
                            stage.getSortOrder(),
                            published,
                            practiced,
                            percent(practiced, published)
                    );
                })
                .toList();
        return new QuestionBankSubjectDetailVO(SubjectVO.from(subject), stages);
    }

    public PageResult<StudentQuestionSummaryVO> questions(Long studentId, Long stageId, Long dimensionId,
                                                          long page, long pageSize) {
        requireStage(stageId);
        LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<Question>()
                .eq(Question::getStageId, stageId)
                .eq(Question::getStatus, "published");
        if (dimensionId != null) {
            wrapper.eq(Question::getDimensionId, dimensionId);
        }
        wrapper.orderByAsc(Question::getId);
        Page<Question> result = questionMapper.selectPage(new Page<>(page, pageSize), wrapper);
        Set<Long> dimensionIds = result.getRecords().stream().map(Question::getDimensionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, AbilityDimension> dimensions = dimensionIds.isEmpty() ? Map.of()
                : dimensionMapper.selectBatchIds(dimensionIds).stream()
                        .collect(Collectors.toMap(AbilityDimension::getId, Function.identity()));
        Set<Long> questionIds = result.getRecords().stream().map(Question::getId)
                .collect(Collectors.toSet());
        Map<Long, StudentPracticedQuestion> practiced = questionIds.isEmpty() ? Map.of()
                : practicedQuestionMapper.selectList(new LambdaQueryWrapper<StudentPracticedQuestion>()
                                .eq(StudentPracticedQuestion::getStudentId, studentId)
                                .in(StudentPracticedQuestion::getQuestionId, questionIds))
                        .stream()
                        .collect(Collectors.toMap(StudentPracticedQuestion::getQuestionId,
                                Function.identity(), (a, b) -> a));
        return PageResult.from(result, question -> {
            AbilityDimension dimension = dimensions.get(question.getDimensionId());
            StudentPracticedQuestion record = practiced.get(question.getId());
            return new StudentQuestionSummaryVO(
                    String.valueOf(question.getId()),
                    question.getQuestionType(),
                    question.getDifficulty(),
                    idString(question.getDimensionId()),
                    dimension == null ? null : dimension.getName(),
                    question.getStem(),
                    question.getFullScore(),
                    question.getPassRatio(),
                    record != null,
                    record == null || record.getLastIsCorrect() == null
                            ? null : Integer.valueOf(1).equals(record.getLastIsCorrect())
            );
        });
    }

    public StudentQuestionDetailVO questionDetail(Long questionId) {
        Question question = requirePublishedQuestion(questionId);
        AbilityDimension dimension = dimensionMapper.selectById(question.getDimensionId());
        List<StudentQuestionOptionVO> options = optionMapper.selectList(
                        new LambdaQueryWrapper<QuestionOption>()
                                .eq(QuestionOption::getQuestionId, questionId)
                                .orderByAsc(QuestionOption::getSortOrder))
                .stream()
                .map(option -> new StudentQuestionOptionVO(option.getOptionKey(), option.getContent()))
                .toList();
        return new StudentQuestionDetailVO(
                String.valueOf(question.getId()),
                question.getQuestionType(),
                question.getDifficulty(),
                idString(question.getDimensionId()),
                dimension == null ? null : dimension.getName(),
                question.getStem(),
                question.getFullScore(),
                question.getPassRatio(),
                options
        );
    }

    private void requireStage(Long stageId) {
        if (stageMapper.selectById(stageId) == null) {
            throw new BizException(ErrorCode.STAGE_NOT_FOUND);
        }
    }

    private Question requirePublishedQuestion(Long questionId) {
        Question question = questionMapper.selectById(questionId);
        if (question == null || !"published".equals(question.getStatus())) {
            throw new BizException(ErrorCode.QUESTION_NOT_FOUND);
        }
        return question;
    }

    private static int percent(long practiced, long total) {
        return total == 0 ? 0 : (int) Math.round(practiced * 100.0 / total);
    }

    private static long nz(Long value) {
        return value == null ? 0L : value;
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }
}
