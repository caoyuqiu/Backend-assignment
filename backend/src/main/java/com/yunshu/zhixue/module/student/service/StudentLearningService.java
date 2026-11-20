package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.CourseLearningRecord;
import com.yunshu.zhixue.module.admin.entity.LearningFootprint;
import com.yunshu.zhixue.module.admin.entity.LearningRoute;
import com.yunshu.zhixue.module.admin.entity.RouteCourse;
import com.yunshu.zhixue.module.admin.entity.StudentLearningEvent;
import com.yunshu.zhixue.module.admin.mapper.CourseLearningRecordMapper;
import com.yunshu.zhixue.module.admin.mapper.LearningFootprintMapper;
import com.yunshu.zhixue.module.admin.mapper.LearningRouteMapper;
import com.yunshu.zhixue.module.admin.mapper.RouteCourseMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentLearningEventMapper;
import com.yunshu.zhixue.module.publicapi.entity.Course;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.CourseMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.module.publicapi.vo.SubjectVO;
import com.yunshu.zhixue.module.student.dto.LearningStateRequest;
import com.yunshu.zhixue.module.student.vo.LearningFootprintVO;
import com.yunshu.zhixue.module.student.vo.LearningRouteSummaryVO;
import com.yunshu.zhixue.module.student.vo.LearningStateVO;
import com.yunshu.zhixue.module.student.vo.LearningSubjectOverviewVO;
import com.yunshu.zhixue.module.student.vo.StudentCourseVO;
import com.yunshu.zhixue.module.student.vo.StudentRouteDetailVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员学习路线与课程学习（C03）。
 */
@Service
@RequiredArgsConstructor
public class StudentLearningService {

    private final SubjectMapper subjectMapper;
    private final LearningRouteMapper routeMapper;
    private final RouteCourseMapper routeCourseMapper;
    private final CourseMapper courseMapper;
    private final CourseLearningRecordMapper learningRecordMapper;
    private final LearningFootprintMapper footprintMapper;
    private final StudentLearningEventMapper learningEventMapper;

    public List<LearningSubjectOverviewVO> subjects(Long studentId) {
        List<Subject> subjects = subjectMapper.selectList(new LambdaQueryWrapper<Subject>()
                .orderByAsc(Subject::getSortOrder));
        List<LearningRoute> routes = routeMapper.selectList(new LambdaQueryWrapper<LearningRoute>()
                .isNull(LearningRoute::getDeletedAt)
                .orderByAsc(LearningRoute::getCreatedAt));
        Map<Long, List<LearningRoute>> routesBySubject = routes.stream()
                .collect(Collectors.groupingBy(LearningRoute::getSubjectId));
        Map<Long, List<Long>> routeCourseIds = routeCourseIds(routes.stream()
                .map(LearningRoute::getId).toList());
        Set<Long> allCourseIds = routeCourseIds.values().stream()
                .flatMap(Collection::stream).collect(Collectors.toSet());
        Map<Long, Course> courses = activeCourses(allCourseIds);
        Map<Long, CourseLearningRecord> learned = learnedRecords(studentId, allCourseIds);

        return subjects.stream().map(subject -> {
            List<LearningRoute> subjectRoutes = routesBySubject.getOrDefault(subject.getId(), List.of());
            Set<Long> subjectCourseIds = subjectRoutes.stream()
                    .flatMap(route -> routeCourseIds.getOrDefault(route.getId(), List.of()).stream())
                    .filter(courses::containsKey)
                    .collect(Collectors.toSet());
            long learnedCount = subjectCourseIds.stream().filter(learned::containsKey).count();
            return new LearningSubjectOverviewVO(
                    SubjectVO.from(subject),
                    subjectRoutes.size(),
                    subjectCourseIds.size(),
                    learnedCount,
                    percent(learnedCount, subjectCourseIds.size())
            );
        }).toList();
    }

    public List<LearningRouteSummaryVO> routes(Long studentId, Long subjectId) {
        List<LearningRoute> routes = routeMapper.selectList(new LambdaQueryWrapper<LearningRoute>()
                .eq(LearningRoute::getSubjectId, subjectId)
                .isNull(LearningRoute::getDeletedAt)
                .orderByAsc(LearningRoute::getCreatedAt));
        if (routes.isEmpty()) {
            return List.of();
        }
        Map<Long, List<Long>> routeCourseIds = routeCourseIds(routes.stream()
                .map(LearningRoute::getId).toList());
        Set<Long> courseIds = routeCourseIds.values().stream()
                .flatMap(Collection::stream).collect(Collectors.toSet());
        Map<Long, Course> courses = activeCourses(courseIds);
        Map<Long, CourseLearningRecord> learned = learnedRecords(studentId, courseIds);
        Subject subject = subjectMapper.selectById(subjectId);
        String subjectName = subject == null ? null : subject.getName();
        return routes.stream()
                .map(route -> toSummary(route, subjectName, routeCourseIds.getOrDefault(route.getId(), List.of()),
                        courses, learned))
                .toList();
    }

    public StudentRouteDetailVO routeDetail(Long studentId, Long routeId) {
        LearningRoute route = requireRoute(routeId);
        List<RouteCourse> links = routeCourseMapper.selectList(new LambdaQueryWrapper<RouteCourse>()
                .eq(RouteCourse::getRouteId, routeId)
                .orderByAsc(RouteCourse::getSortOrder));
        Set<Long> courseIds = links.stream().map(RouteCourse::getCourseId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Course> courses = activeCourses(courseIds);
        Map<Long, CourseLearningRecord> learned = learnedRecords(studentId, courseIds);
        List<StudentCourseVO> courseVOs = links.stream()
                .filter(link -> courses.containsKey(link.getCourseId()))
                .map(link -> toCourseVO(courses.get(link.getCourseId()), link.getSortOrder(), learned))
                .toList();
        long learnedCount = courseVOs.stream().filter(StudentCourseVO::learned).count();
        Subject subject = subjectMapper.selectById(route.getSubjectId());
        return new StudentRouteDetailVO(
                String.valueOf(route.getId()),
                idString(route.getSubjectId()),
                subject == null ? null : subject.getName(),
                route.getName(),
                route.getDifficulty(),
                route.getDescription(),
                courseVOs.size(),
                learnedCount,
                percent(learnedCount, courseVOs.size()),
                toInstant(route.getCreatedAt()),
                courseVOs
        );
    }

    public StudentCourseVO courseDetail(Long studentId, Long courseId) {
        Course course = requireCourse(courseId);
        CourseLearningRecord record = learningRecordMapper.selectOne(
                new LambdaQueryWrapper<CourseLearningRecord>()
                        .eq(CourseLearningRecord::getStudentId, studentId)
                        .eq(CourseLearningRecord::getCourseId, courseId));
        return toCourseVO(course, null, record);
    }

    public LearningFootprintVO recordFootprint(Long studentId, Long courseId) {
        requireCourse(courseId);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LearningFootprint footprint = new LearningFootprint();
        footprint.setStudentId(studentId);
        footprint.setCourseId(courseId);
        footprint.setClickedAt(now);
        footprintMapper.insert(footprint);
        return new LearningFootprintVO(String.valueOf(footprint.getId()), String.valueOf(courseId),
                toInstant(now));
    }

    @Transactional
    public LearningStateVO updateLearningState(Long studentId, Long courseId, LearningStateRequest request) {
        requireCourse(courseId);
        boolean target = Boolean.TRUE.equals(request.getIsLearned());
        CourseLearningRecord record = learningRecordMapper.selectOne(
                new LambdaQueryWrapper<CourseLearningRecord>()
                        .eq(CourseLearningRecord::getStudentId, studentId)
                        .eq(CourseLearningRecord::getCourseId, courseId));
        boolean wasLearned = record != null && Integer.valueOf(1).equals(record.getIsLearned());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime learnedAt = wasLearned ? record.getLearnedAt() : null;

        if (target && !wasLearned) {
            if (record == null) {
                CourseLearningRecord created = new CourseLearningRecord();
                created.setStudentId(studentId);
                created.setCourseId(courseId);
                created.setIsLearned(1);
                created.setLearnedAt(now);
                learningRecordMapper.insert(created);
            } else {
                learningRecordMapper.update(null, new UpdateWrapper<CourseLearningRecord>()
                        .eq("id", record.getId())
                        .set("is_learned", 1)
                        .set("learned_at", now));
            }
            learnedAt = now;
            writeLearnedEvent(studentId, courseId, now);
        } else if (!target && wasLearned) {
            learningRecordMapper.update(null, new UpdateWrapper<CourseLearningRecord>()
                    .eq("id", record.getId())
                    .set("is_learned", 0)
                    .set("learned_at", null));
            learnedAt = null;
        }
        return new LearningStateVO(String.valueOf(courseId), target, toInstant(learnedAt));
    }

    private LearningRouteSummaryVO toSummary(LearningRoute route, String subjectName, List<Long> courseIds,
                                             Map<Long, Course> courses,
                                             Map<Long, CourseLearningRecord> learned) {
        List<Long> activeIds = courseIds.stream().filter(courses::containsKey).distinct().toList();
        long learnedCount = activeIds.stream().filter(learned::containsKey).count();
        return new LearningRouteSummaryVO(
                String.valueOf(route.getId()),
                idString(route.getSubjectId()),
                subjectName,
                route.getName(),
                route.getDifficulty(),
                route.getDescription(),
                activeIds.size(),
                learnedCount,
                percent(learnedCount, activeIds.size()),
                toInstant(route.getCreatedAt())
        );
    }

    private StudentCourseVO toCourseVO(Course course, Integer sortOrder,
                                       Map<Long, CourseLearningRecord> learned) {
        CourseLearningRecord record = learned.get(course.getId());
        return toCourseVO(course, sortOrder, record);
    }

    private StudentCourseVO toCourseVO(Course course, Integer sortOrder, CourseLearningRecord record) {
        boolean isLearned = record != null && Integer.valueOf(1).equals(record.getIsLearned());
        return new StudentCourseVO(
                String.valueOf(course.getId()),
                idString(course.getSubjectId()),
                course.getTitle(),
                course.getBilibiliUrl(),
                course.getUpName(),
                course.getDurationText(),
                course.getCoverUrl(),
                course.getDescription(),
                sortOrder,
                isLearned,
                isLearned ? toInstant(record.getLearnedAt()) : null
        );
    }

    private Map<Long, List<Long>> routeCourseIds(List<Long> routeIds) {
        if (routeIds.isEmpty()) {
            return Map.of();
        }
        return routeCourseMapper.selectList(new LambdaQueryWrapper<RouteCourse>()
                        .in(RouteCourse::getRouteId, routeIds)
                        .orderByAsc(RouteCourse::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(RouteCourse::getRouteId,
                        Collectors.mapping(RouteCourse::getCourseId, Collectors.toList())));
    }

    private Map<Long, Course> activeCourses(Collection<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return Map.of();
        }
        return courseMapper.selectBatchIds(courseIds).stream()
                .filter(course -> course.getDeletedAt() == null)
                .collect(Collectors.toMap(Course::getId, Function.identity()));
    }

    private Map<Long, CourseLearningRecord> learnedRecords(Long studentId, Collection<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return Map.of();
        }
        return learningRecordMapper.selectList(new LambdaQueryWrapper<CourseLearningRecord>()
                        .eq(CourseLearningRecord::getStudentId, studentId)
                        .eq(CourseLearningRecord::getIsLearned, 1)
                        .in(CourseLearningRecord::getCourseId, courseIds))
                .stream()
                .collect(Collectors.toMap(CourseLearningRecord::getCourseId, Function.identity(), (a, b) -> a));
    }

    private void writeLearnedEvent(Long studentId, Long courseId, LocalDateTime occurredAt) {
        StudentLearningEvent event = new StudentLearningEvent();
        event.setStudentId(studentId);
        event.setEventType("course_marked_learned");
        event.setRelatedId(courseId);
        event.setOccurredAt(occurredAt);
        learningEventMapper.insert(event);
    }

    private LearningRoute requireRoute(Long routeId) {
        LearningRoute route = routeMapper.selectById(routeId);
        if (route == null || route.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ROUTE_NOT_FOUND);
        }
        return route;
    }

    private Course requireCourse(Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null || course.getDeletedAt() != null) {
            throw new BizException(ErrorCode.COURSE_NOT_FOUND);
        }
        return course;
    }

    private static int percent(long learned, long total) {
        return total == 0 ? 0 : (int) Math.round(learned * 100.0 / total);
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
