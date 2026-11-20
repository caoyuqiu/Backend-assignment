package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.StageCreateRequest;
import com.yunshu.zhixue.module.admin.dto.StageOrderRequest;
import com.yunshu.zhixue.module.admin.dto.StageUpdateRequest;
import com.yunshu.zhixue.module.admin.dto.SubjectOrderRequest;
import com.yunshu.zhixue.module.admin.dto.SubjectUpdateRequest;
import com.yunshu.zhixue.module.admin.vo.StageAdminVO;
import com.yunshu.zhixue.module.admin.vo.SubjectAdminVO;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.StageMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 学科与阶段管理（A03）。
 */
@Service
@RequiredArgsConstructor
public class SubjectStageService {

    private final SubjectMapper subjectMapper;
    private final StageMapper stageMapper;
    private final QuestionMapper questionMapper;
    private final InterviewQuestionMapper interviewQuestionMapper;
    private final OperationLogService operationLogService;

    public List<SubjectAdminVO> listSubjects() {
        List<Subject> subjects = subjectMapper.selectList(
                new LambdaQueryWrapper<Subject>().orderByAsc(Subject::getSortOrder));
        return subjects.stream().map(this::toSubjectVO).toList();
    }

    @Transactional
    public SubjectAdminVO updateSubject(Long subjectId, SubjectUpdateRequest request,
                                        HttpServletRequest servletRequest) {
        Subject subject = requireSubject(subjectId);
        Integer targetSort = request.getSortOrder() == null ? subject.getSortOrder() : request.getSortOrder();
        if (request.getSortOrder() != null && !request.getSortOrder().equals(subject.getSortOrder())) {
            Long conflict = subjectMapper.selectCount(new LambdaQueryWrapper<Subject>()
                    .eq(Subject::getSortOrder, request.getSortOrder())
                    .ne(Subject::getId, subjectId));
            if (conflict != null && conflict > 0) {
                throw new BizException(ErrorCode.SUBJECT_SORT_CONFLICT);
            }
        }
        String beforeDescription = subject.getDescription();
        Integer beforeSort = subject.getSortOrder();
        subjectMapper.update(null, new UpdateWrapper<Subject>()
                .eq("id", subjectId)
                .set("description", request.getDescription())
                .set("sort_order", targetSort));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("subject_id", String.valueOf(subjectId));
        detail.put("before_description", beforeDescription);
        detail.put("after_description", request.getDescription());
        detail.put("before_sort_order", beforeSort);
        detail.put("after_sort_order", targetSort);
        operationLogService.record("subject.update", "subject", String.valueOf(subjectId),
                "success", detail, servletRequest);
        return toSubjectVO(requireSubject(subjectId));
    }

    @Transactional
    public List<SubjectAdminVO> reorderSubjects(SubjectOrderRequest request, HttpServletRequest servletRequest) {
        List<Subject> all = subjectMapper.selectList(null);
        List<Long> ids = request.getSubjectIds();
        Set<Long> existing = all.stream().map(Subject::getId).collect(Collectors.toSet());
        validateFullOrder(ids, existing, "学科");
        for (int i = 0; i < ids.size(); i++) {
            updateSubjectSort(ids.get(i), 1000 + i);
        }
        for (int i = 0; i < ids.size(); i++) {
            updateSubjectSort(ids.get(i), i + 1);
        }
        operationLogService.record("subject.reorder", "subject", null, "success",
                Map.of("subject_ids", ids.stream().map(String::valueOf).toList()), servletRequest);
        return listSubjects();
    }

    public List<StageAdminVO> listStages(Long subjectId) {
        requireSubject(subjectId);
        return stageMapper.selectList(new LambdaQueryWrapper<Stage>()
                        .eq(Stage::getSubjectId, subjectId)
                        .orderByAsc(Stage::getSortOrder))
                .stream().map(this::toStageVO).toList();
    }

    @Transactional
    public StageAdminVO createStage(Long subjectId, StageCreateRequest request,
                                    HttpServletRequest servletRequest) {
        requireSubject(subjectId);
        String name = request.getName().trim();
        Long nameExists = stageMapper.selectCount(new LambdaQueryWrapper<Stage>()
                .eq(Stage::getSubjectId, subjectId)
                .eq(Stage::getName, name));
        if (nameExists != null && nameExists > 0) {
            throw new BizException(ErrorCode.STAGE_NAME_EXISTS);
        }
        int sortOrder = request.getSortOrder() == null ? nextStageSort(subjectId) : request.getSortOrder();
        if (request.getSortOrder() != null) {
            Long conflict = stageMapper.selectCount(new LambdaQueryWrapper<Stage>()
                    .eq(Stage::getSubjectId, subjectId)
                    .eq(Stage::getSortOrder, sortOrder));
            if (conflict != null && conflict > 0) {
                throw new BizException(ErrorCode.STAGE_SORT_CONFLICT);
            }
        }
        Stage stage = new Stage();
        stage.setSubjectId(subjectId);
        stage.setName(name);
        stage.setDescription(request.getDescription());
        stage.setSortOrder(sortOrder);
        stageMapper.insert(stage);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("subject_id", String.valueOf(subjectId));
        detail.put("name", name);
        detail.put("sort_order", sortOrder);
        operationLogService.record("stage.create", "stage", String.valueOf(stage.getId()),
                "success", detail, servletRequest);
        return toStageVO(stage);
    }

    @Transactional
    public StageAdminVO updateStage(Long stageId, StageUpdateRequest request,
                                    HttpServletRequest servletRequest) {
        Stage stage = requireStage(stageId);
        String name = request.getName().trim();
        Long nameConflict = stageMapper.selectCount(new LambdaQueryWrapper<Stage>()
                .eq(Stage::getSubjectId, stage.getSubjectId())
                .eq(Stage::getName, name)
                .ne(Stage::getId, stageId));
        if (nameConflict != null && nameConflict > 0) {
            throw new BizException(ErrorCode.STAGE_NAME_EXISTS);
        }
        int sortOrder = request.getSortOrder() == null ? stage.getSortOrder() : request.getSortOrder();
        if (request.getSortOrder() != null && !request.getSortOrder().equals(stage.getSortOrder())) {
            Long conflict = stageMapper.selectCount(new LambdaQueryWrapper<Stage>()
                    .eq(Stage::getSubjectId, stage.getSubjectId())
                    .eq(Stage::getSortOrder, sortOrder)
                    .ne(Stage::getId, stageId));
            if (conflict != null && conflict > 0) {
                throw new BizException(ErrorCode.STAGE_SORT_CONFLICT);
            }
        }
        String beforeName = stage.getName();
        String beforeDescription = stage.getDescription();
        Integer beforeSort = stage.getSortOrder();
        stageMapper.update(null, new UpdateWrapper<Stage>()
                .eq("id", stageId)
                .set("name", name)
                .set("description", request.getDescription())
                .set("sort_order", sortOrder));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("stage_id", String.valueOf(stageId));
        detail.put("subject_id", String.valueOf(stage.getSubjectId()));
        detail.put("before_name", beforeName);
        detail.put("after_name", name);
        detail.put("before_description", beforeDescription);
        detail.put("after_description", request.getDescription());
        detail.put("before_sort_order", beforeSort);
        detail.put("after_sort_order", sortOrder);
        operationLogService.record("stage.update", "stage", String.valueOf(stageId),
                "success", detail, servletRequest);
        return toStageVO(requireStage(stageId));
    }

    @Transactional
    public Map<String, Object> deleteStage(Long stageId, HttpServletRequest servletRequest) {
        Stage stage = requireStage(stageId);
        long questions = nz(stageMapper.countQuestions(stageId));
        long mappings = nz(stageMapper.countDimensionMappings(stageId));
        long practices = nz(stageMapper.countPracticeSessions(stageId));
        Map<String, Object> references = new LinkedHashMap<>();
        references.put("questions", questions);
        references.put("dimension_mappings", mappings);
        references.put("practice_sessions", practices);
        if (questions + mappings + practices > 0) {
            String message = String.format("阶段已被引用（题目 %d、维度映射 %d、练习记录 %d），无法删除",
                    questions, mappings, practices);
            throw new BizException(ErrorCode.STAGE_REFERENCED, message, Map.of("references", references));
        }
        stageMapper.deleteById(stageId);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("subject_id", String.valueOf(stage.getSubjectId()));
        detail.put("name", stage.getName());
        operationLogService.record("stage.delete", "stage", String.valueOf(stageId),
                "success", detail, servletRequest);
        return Map.of("deleted", true, "references", references);
    }

    @Transactional
    public List<StageAdminVO> reorderStages(Long subjectId, StageOrderRequest request,
                                            HttpServletRequest servletRequest) {
        requireSubject(subjectId);
        List<Stage> all = stageMapper.selectList(new LambdaQueryWrapper<Stage>()
                .eq(Stage::getSubjectId, subjectId));
        List<Long> ids = request.getStageIds();
        Set<Long> existing = all.stream().map(Stage::getId).collect(Collectors.toSet());
        validateFullOrder(ids, existing, "阶段");
        for (int i = 0; i < ids.size(); i++) {
            updateStageSort(ids.get(i), 1000 + i);
        }
        for (int i = 0; i < ids.size(); i++) {
            updateStageSort(ids.get(i), i + 1);
        }
        operationLogService.record("stage.reorder", "stage", null, "success",
                Map.of("subject_id", String.valueOf(subjectId),
                        "stage_ids", ids.stream().map(String::valueOf).toList()), servletRequest);
        return listStages(subjectId);
    }

    private void updateSubjectSort(Long id, int sortOrder) {
        Subject temp = new Subject();
        temp.setId(id);
        temp.setSortOrder(sortOrder);
        subjectMapper.updateById(temp);
    }

    private void updateStageSort(Long id, int sortOrder) {
        Stage temp = new Stage();
        temp.setId(id);
        temp.setSortOrder(sortOrder);
        stageMapper.updateById(temp);
    }

    private void validateFullOrder(List<Long> ids, Set<Long> existing, String label) {
        if (ids == null || ids.size() != existing.size()
                || new HashSet<>(ids).size() != ids.size()
                || !existing.containsAll(ids)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "必须包含全部" + label + "且不能重复");
        }
    }

    private int nextStageSort(Long subjectId) {
        List<Stage> stages = stageMapper.selectList(new LambdaQueryWrapper<Stage>()
                .eq(Stage::getSubjectId, subjectId)
                .orderByDesc(Stage::getSortOrder)
                .last("LIMIT 1"));
        return stages.isEmpty() ? 1 : stages.get(0).getSortOrder() + 1;
    }

    private Subject requireSubject(Long subjectId) {
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new BizException(ErrorCode.SUBJECT_NOT_FOUND);
        }
        return subject;
    }

    private Stage requireStage(Long stageId) {
        Stage stage = stageMapper.selectById(stageId);
        if (stage == null) {
            throw new BizException(ErrorCode.STAGE_NOT_FOUND);
        }
        return stage;
    }

    private SubjectAdminVO toSubjectVO(Subject subject) {
        Long id = subject.getId();
        long stageCount = nz(stageMapper.selectCount(
                new LambdaQueryWrapper<Stage>().eq(Stage::getSubjectId, id)));
        long questions = nz(questionMapper.countPublishedBySubject(id));
        long interviews = nz(interviewQuestionMapper.countPublishedBySubject(id));
        return new SubjectAdminVO(
                String.valueOf(id),
                subject.getName(),
                subject.getDescription(),
                subject.getSortOrder(),
                stageCount,
                questions,
                interviews
        );
    }

    private StageAdminVO toStageVO(Stage stage) {
        long published = nz(questionMapper.countPublishedByStage(stage.getId()));
        return new StageAdminVO(
                String.valueOf(stage.getId()),
                String.valueOf(stage.getSubjectId()),
                stage.getName(),
                stage.getDescription(),
                stage.getSortOrder(),
                published
        );
    }

    private static long nz(Long value) {
        return value == null ? 0L : value;
    }
}
