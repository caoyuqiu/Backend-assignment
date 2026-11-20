package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.LearningRouteRequest;
import com.yunshu.zhixue.module.admin.dto.RouteCoursesRequest;
import com.yunshu.zhixue.module.admin.entity.CourseSubject;
import com.yunshu.zhixue.module.admin.entity.LearningRoute;
import com.yunshu.zhixue.module.admin.entity.RouteCourse;
import com.yunshu.zhixue.module.admin.mapper.CourseSubjectMapper;
import com.yunshu.zhixue.module.admin.mapper.LearningRouteMapper;
import com.yunshu.zhixue.module.admin.mapper.RouteCourseMapper;
import com.yunshu.zhixue.module.admin.vo.LearningRouteVO;
import com.yunshu.zhixue.module.admin.vo.RouteCourseVO;
import com.yunshu.zhixue.module.publicapi.entity.Course;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.CourseMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学习路线管理（A08）。
 */
@Service
@RequiredArgsConstructor
public class LearningRouteService {

    private final LearningRouteMapper learningRouteMapper;
    private final RouteCourseMapper routeCourseMapper;
    private final CourseSubjectMapper courseSubjectMapper;
    private final CourseMapper courseMapper;
    private final SubjectMapper subjectMapper;
    private final OperationLogService operationLogService;

    public PageResult<LearningRouteVO> list(Long subjectId, String keyword, long page, long pageSize) {
        LambdaQueryWrapper<LearningRoute> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNull(LearningRoute::getDeletedAt);
        if (subjectId != null) {
            wrapper.eq(LearningRoute::getSubjectId, subjectId);
        }
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(LearningRoute::getName, keyword.trim());
        }
        wrapper.orderByDesc(LearningRoute::getCreatedAt);
        Page<LearningRoute> result = learningRouteMapper.selectPage(new Page<>(page, pageSize), wrapper);
        return PageResult.from(result, route -> toVO(route, false));
    }

    public LearningRouteVO detail(Long routeId) {
        return toVO(requireRoute(routeId), true);
    }

    @Transactional
    public LearningRouteVO create(LearningRouteRequest request, HttpServletRequest servletRequest) {
        if (request.getSubjectId() == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请选择所属学科");
        }
        Subject subject = requireSubject(request.getSubjectId());
        validateDifficulty(request.getDifficulty());

        LearningRoute route = new LearningRoute();
        route.setSubjectId(subject.getId());
        route.setName(request.getName().trim());
        route.setDifficulty(request.getDifficulty());
        route.setDescription(trimToNull(request.getDescription()));
        route.setCreatedBy(AuthContext.currentId());
        learningRouteMapper.insert(route);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("route_id", String.valueOf(route.getId()));
        detail.put("subject_id", String.valueOf(subject.getId()));
        detail.put("name", route.getName());
        detail.put("difficulty", route.getDifficulty());
        operationLogService.record("learning_route.create", "learning_route",
                String.valueOf(route.getId()), "success", detail, servletRequest);
        return toVO(requireRoute(route.getId()), true);
    }

    @Transactional
    public LearningRouteVO update(Long routeId, LearningRouteRequest request,
                                  HttpServletRequest servletRequest) {
        LearningRoute route = requireRoute(routeId);
        if (request.getSubjectId() != null && !Objects.equals(request.getSubjectId(), route.getSubjectId())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不允许变更所属学科");
        }
        validateDifficulty(request.getDifficulty());
        String beforeName = route.getName();
        String beforeDifficulty = route.getDifficulty();
        String beforeDescription = route.getDescription();
        learningRouteMapper.update(null, new UpdateWrapper<LearningRoute>()
                .eq("id", routeId)
                .isNull("deleted_at")
                .set("name", request.getName().trim())
                .set("difficulty", request.getDifficulty())
                .set("description", trimToNull(request.getDescription())));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("route_id", String.valueOf(routeId));
        detail.put("before_name", beforeName);
        detail.put("after_name", request.getName().trim());
        detail.put("before_difficulty", beforeDifficulty);
        detail.put("after_difficulty", request.getDifficulty());
        detail.put("before_description", beforeDescription);
        detail.put("after_description", trimToNull(request.getDescription()));
        operationLogService.record("learning_route.update", "learning_route",
                String.valueOf(routeId), "success", detail, servletRequest);
        return toVO(requireRoute(routeId), true);
    }

    @Transactional
    public Map<String, Object> delete(Long routeId, HttpServletRequest servletRequest) {
        LearningRoute route = requireRoute(routeId);
        learningRouteMapper.update(null, new UpdateWrapper<LearningRoute>()
                .eq("id", routeId)
                .isNull("deleted_at")
                .set("deleted_at", LocalDateTime.now(ZoneOffset.UTC)));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("route_id", String.valueOf(routeId));
        detail.put("name", route.getName());
        detail.put("subject_id", String.valueOf(route.getSubjectId()));
        operationLogService.record("learning_route.delete", "learning_route",
                String.valueOf(routeId), "success", detail, servletRequest);
        return Map.of("deleted", true);
    }

    @Transactional
    public LearningRouteVO setCourses(Long routeId, RouteCoursesRequest request,
                                      HttpServletRequest servletRequest) {
        LearningRoute route = requireRoute(routeId);
        List<Long> courseIds = request.getCourseIds() == null ? List.of() : request.getCourseIds();
        if (courseIds.stream().anyMatch(Objects::isNull)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "课程 ID 不能为空");
        }
        if (new HashSet<>(courseIds).size() != courseIds.size()) {
            throw new BizException(ErrorCode.ROUTE_COURSE_DUPLICATE);
        }
        List<String> beforeCourseIds = routeCourseMapper.selectList(
                        new LambdaQueryWrapper<RouteCourse>()
                                .eq(RouteCourse::getRouteId, routeId)
                                .orderByAsc(RouteCourse::getSortOrder))
                .stream().map(link -> String.valueOf(link.getCourseId())).toList();

        if (!courseIds.isEmpty()) {
            validateCoursesForRoute(route, courseIds);
        }

        routeCourseMapper.delete(new LambdaQueryWrapper<RouteCourse>().eq(RouteCourse::getRouteId, routeId));
        int order = 1;
        for (Long courseId : courseIds) {
            RouteCourse link = new RouteCourse();
            link.setRouteId(routeId);
            link.setCourseId(courseId);
            link.setSortOrder(order++);
            routeCourseMapper.insert(link);
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("route_id", String.valueOf(routeId));
        detail.put("before_course_ids", beforeCourseIds);
        detail.put("after_course_ids", courseIds.stream().map(String::valueOf).toList());
        operationLogService.record("learning_route.courses_update", "learning_route",
                String.valueOf(routeId), "success", detail, servletRequest);
        return toVO(requireRoute(routeId), true);
    }

    private void validateCoursesForRoute(LearningRoute route, List<Long> courseIds) {
        List<Course> courses = courseMapper.selectBatchIds(courseIds);
        Map<Long, Course> courseMap = courses.stream()
                .collect(Collectors.toMap(Course::getId, Function.identity()));
        for (Long courseId : courseIds) {
            Course course = courseMap.get(courseId);
            if (course == null || course.getDeletedAt() != null) {
                throw new BizException(ErrorCode.ROUTE_COURSE_NOT_FOUND);
            }
        }
        List<CourseSubject> links = courseSubjectMapper.selectList(
                new LambdaQueryWrapper<CourseSubject>().in(CourseSubject::getCourseId, courseIds));
        Map<Long, Set<Long>> subjectMap = links.stream().collect(Collectors.groupingBy(
                CourseSubject::getCourseId,
                Collectors.mapping(CourseSubject::getSubjectId, Collectors.toSet())));
        for (Long courseId : courseIds) {
            Course course = courseMap.get(courseId);
            Set<Long> subjectIds = subjectMap.get(courseId);
            boolean hasSubject = subjectIds == null || subjectIds.isEmpty()
                    ? Objects.equals(course.getSubjectId(), route.getSubjectId())
                    : subjectIds.contains(route.getSubjectId());
            if (!hasSubject) {
                throw new BizException(ErrorCode.ROUTE_COURSE_SUBJECT_MISMATCH);
            }
        }
    }

    private LearningRouteVO toVO(LearningRoute route, boolean withCourses) {
        Subject subject = subjectMapper.selectById(route.getSubjectId());
        List<RouteCourseVO> courses = withCourses ? loadRouteCourses(route) : List.of();
        long courseCount = withCourses ? courses.size() : nz(routeCourseMapper.countActiveCourses(route.getId()));
        return new LearningRouteVO(
                String.valueOf(route.getId()),
                String.valueOf(route.getSubjectId()),
                subject == null ? null : subject.getName(),
                route.getName(),
                route.getDifficulty(),
                route.getDescription(),
                courseCount,
                toInstant(route.getCreatedAt()),
                toInstant(route.getUpdatedAt()),
                courses
        );
    }

    private List<RouteCourseVO> loadRouteCourses(LearningRoute route) {
        List<RouteCourse> links = routeCourseMapper.selectList(
                new LambdaQueryWrapper<RouteCourse>()
                        .eq(RouteCourse::getRouteId, route.getId())
                        .orderByAsc(RouteCourse::getSortOrder));
        if (links.isEmpty()) {
            return List.of();
        }
        List<Long> courseIds = links.stream().map(RouteCourse::getCourseId).toList();
        List<Course> courses = courseMapper.selectBatchIds(courseIds);
        Map<Long, Course> courseMap = courses.stream()
                .filter(course -> course.getDeletedAt() == null)
                .collect(Collectors.toMap(Course::getId, Function.identity()));

        List<CourseSubject> courseSubjectLinks = courseSubjectMapper.selectList(
                new LambdaQueryWrapper<CourseSubject>().in(CourseSubject::getCourseId, courseIds));
        Map<Long, Set<Long>> courseSubjects = new HashMap<>();
        Set<Long> allSubjectIds = new HashSet<>();
        for (CourseSubject link : courseSubjectLinks) {
            courseSubjects.computeIfAbsent(link.getCourseId(), key -> new LinkedHashSet<>())
                    .add(link.getSubjectId());
            allSubjectIds.add(link.getSubjectId());
        }
        Map<Long, String> subjectNames = allSubjectIds.isEmpty() ? Map.of()
                : subjectMapper.selectBatchIds(allSubjectIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Subject::getName));

        List<RouteCourseVO> result = new ArrayList<>();
        int displayOrder = 1;
        for (RouteCourse link : links) {
            Course course = courseMap.get(link.getCourseId());
            if (course == null) {
                continue;
            }
            Set<Long> ids = courseSubjects.get(course.getId());
            if (ids == null || ids.isEmpty()) {
                ids = new LinkedHashSet<>();
                if (course.getSubjectId() != null) {
                    ids.add(course.getSubjectId());
                }
            }
            List<String> stringIds = ids.stream().map(String::valueOf).toList();
            List<String> names = ids.stream().map(subjectNames::get)
                    .filter(Objects::nonNull).toList();
            result.add(new RouteCourseVO(
                    String.valueOf(course.getId()),
                    course.getTitle(),
                    course.getBilibiliUrl(),
                    course.getUpName(),
                    course.getDurationText(),
                    course.getCoverUrl(),
                    stringIds,
                    names,
                    displayOrder++
            ));
        }
        return result;
    }

    private LearningRoute requireRoute(Long routeId) {
        LearningRoute route = learningRouteMapper.selectById(routeId);
        if (route == null || route.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ROUTE_NOT_FOUND);
        }
        return route;
    }

    private Subject requireSubject(Long subjectId) {
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new BizException(ErrorCode.SUBJECT_NOT_FOUND);
        }
        return subject;
    }

    private void validateDifficulty(String difficulty) {
        if (!"easy".equals(difficulty) && !"medium".equals(difficulty) && !"hard".equals(difficulty)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "难度只能为 easy / medium / hard");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static long nz(Long value) {
        return value == null ? 0L : value;
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
