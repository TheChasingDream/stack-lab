package com.thechasingdream.codertest.service.impl;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.mapper.UserLevelMapper;
import com.thechasingdream.codertest.model.dto.ai.ResultReportResponse;
import com.thechasingdream.codertest.model.dto.level.SubmitAnswerRequest;
import com.thechasingdream.codertest.model.entity.Level;
import com.thechasingdream.codertest.model.entity.User;
import com.thechasingdream.codertest.model.entity.UserLevel;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import com.thechasingdream.codertest.service.AiQuotaService;
import com.thechasingdream.codertest.service.LevelService;
import com.thechasingdream.codertest.service.RedisLock;
import com.thechasingdream.codertest.service.UserService;
import com.thechasingdream.codertest.service.ai.ResultReportAiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 提交答案的服务端校验：选项归属、去重、重复提交拦截、AI 报告数值夹取。
 * 纯 Mockito 单元测试，不依赖数据库/Redis/AI。
 */
@ExtendWith(MockitoExtension.class)
class UserLevelServiceImplTest {

    @Mock
    private LevelService levelService;

    @Mock
    private UserService userService;

    @Mock
    private ResultReportAiService resultReportAiService;

    @Mock
    private UserLevelResultSaver userLevelResultSaver;

    @Mock
    private AiQuotaService aiQuotaService;

    @Mock
    private RedisLock redisLock;

    @Mock
    private UserLevelMapper userLevelMapper;

    private UserLevelServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserLevelServiceImpl();
        ReflectionTestUtils.setField(service, "levelService", levelService);
        ReflectionTestUtils.setField(service, "userService", userService);
        ReflectionTestUtils.setField(service, "resultReportAiService", resultReportAiService);
        ReflectionTestUtils.setField(service, "userLevelResultSaver", userLevelResultSaver);
        ReflectionTestUtils.setField(service, "aiQuotaService", aiQuotaService);
        ReflectionTestUtils.setField(service, "redisLock", redisLock);
        ReflectionTestUtils.setField(service, "baseMapper", userLevelMapper);

        when(levelService.getById("100")).thenReturn(buildLevel());
        when(userService.getById("1")).thenReturn(buildUser());
        lenient().when(userLevelMapper.selectCount(any())).thenReturn(0L);
        lenient().when(redisLock.tryLock(anyString(), any(Duration.class))).thenReturn("lock-token");
    }

    @Test
    void rejectsOptionNotBelongingToLevelBeforeCallingAi() {
        SubmitAnswerRequest request = buildRequest(List.of("A", "不存在的选项"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.submitAnswer(request, "1"));

        assertTrue(ex.getMessage().contains("不属于本关卡"), ex.getMessage());
        verifyNoInteractions(resultReportAiService);
        verifyNoInteractions(userLevelResultSaver);
        verifyNoInteractions(aiQuotaService);
    }

    @Test
    void propagatesQuotaExhaustedWithoutCallingAi() {
        doThrow(new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "今日个人 AI 调用额度已用完，请明天再试"))
                .when(aiQuotaService).consume(1L);
        SubmitAnswerRequest request = buildRequest(List.of("A"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.submitAnswer(request, "1"));

        assertEquals(ErrorCode.TOO_MANY_REQUESTS.getCode(), ex.getCode());
        assertTrue(ex.getMessage().contains("额度已用完"), ex.getMessage());
        verifyNoInteractions(resultReportAiService);
        verifyNoInteractions(userLevelResultSaver);
    }

    @Test
    void rejectsAlreadyAnsweredLevel() {
        when(userLevelMapper.selectCount(any())).thenReturn(1L);
        SubmitAnswerRequest request = buildRequest(List.of("A"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.submitAnswer(request, "1"));

        assertTrue(ex.getMessage().contains("已完成作答"), ex.getMessage());
        verifyNoInteractions(resultReportAiService);
    }

    @Test
    void rejectsConcurrentSubmitWhenLockIsHeld() {
        when(redisLock.tryLock(eq("lock:submit:1:100"), any(Duration.class))).thenReturn(null);
        SubmitAnswerRequest request = buildRequest(List.of("A"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.submitAnswer(request, "1"));

        assertTrue(ex.getMessage().contains("正在评分中"), ex.getMessage());
        verifyNoInteractions(aiQuotaService);
        verifyNoInteractions(resultReportAiService);
        verifyNoInteractions(userLevelResultSaver);
        verify(redisLock, never()).unlock(anyString(), anyString());
    }

    @Test
    void dedupesOptionsAndClampsAiReportValues() {
        SubmitAnswerRequest request = buildRequest(List.of("A", "A", "C"));
        when(resultReportAiService.generateResultReport(anyString())).thenReturn(buildReport(150, 99999));

        UserLevel result = service.submitAnswer(request, "1");

        assertEquals(100, result.getScore());
        assertEquals(3000, result.getSalaryChange());
        assertEquals("[\"A\",\"C\"]", result.getUserOptions(), "重复选项应去重后再落库");
        assertEquals("", result.getSuggest());
        assertEquals("", result.getRecommendedQuestions());

        ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
        verify(resultReportAiService).generateResultReport(messageCaptor.capture());
        String userMessage = messageCaptor.getValue();
        assertTrue(userMessage.contains("<<<DATA"), "关卡与作答数据应放在数据定界符内");
        assertTrue(userMessage.contains("DATA>>>"));
        assertTrue(userMessage.contains("- 用户共选择 2 项"), "提示词统计应基于去重后的选项");
        assertTrue(userMessage.contains("选对 1 项"));
        assertTrue(userMessage.contains("选错 1 项"));
        assertTrue(userMessage.contains("漏选 1 项"));

        ArgumentCaptor<UserLevel> saverCaptor = ArgumentCaptor.forClass(UserLevel.class);
        verify(userLevelResultSaver).saveResultAndAdjustSalary(saverCaptor.capture(), eq("1"), eq(3000));
        assertEquals(100, saverCaptor.getValue().getScore());
        verify(aiQuotaService).consume(1L);
        verify(redisLock).unlock("lock:submit:1:100", "lock-token");
    }

    private SubmitAnswerRequest buildRequest(List<String> options) {
        SubmitAnswerRequest request = new SubmitAnswerRequest();
        request.setLevelId("100");
        request.setUserOptions(options);
        return request;
    }

    private Level buildLevel() {
        Level level = new Level();
        level.setId(100L);
        level.setLevelName("测试关卡");
        level.setLevelDesc("需求描述");
        level.setDirection("Java后端开发");
        level.setOptions("[{\"optionName\":\"A\",\"trueAnswer\":true},"
                + "{\"optionName\":\"B\",\"trueAnswer\":true},"
                + "{\"optionName\":\"C\",\"trueAnswer\":false},"
                + "{\"optionName\":\"D\",\"trueAnswer\":false}]");
        return level;
    }

    private User buildUser() {
        User user = new User();
        user.setId(1L);
        user.setSalary(10000);
        return user;
    }

    private ResultReportResponse buildReport(int score, int salaryChange) {
        ResultReportResponse response = new ResultReportResponse();
        response.setScore(score);
        response.setSalaryChange(salaryChange);
        response.setComment("不错");
        response.setReason("理由");
        response.setStandardAnswer("详细解析");
        return response;
    }
}
