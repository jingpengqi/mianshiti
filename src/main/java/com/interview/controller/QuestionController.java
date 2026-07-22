package com.interview.controller;

import com.interview.common.exception.BusinessException;
import com.interview.common.result.Result;
import com.interview.common.result.ResultCode;
import com.interview.dto.common.PageRespDTO;
import com.interview.dto.question.*;
import com.interview.service.QuestionService;
import com.interview.util.IdempotentUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 面试题 Controller
 * <p>
 * 接口路径前缀：/api/question
 */
@Slf4j
@RestController
@RequestMapping("/api/question")
@RequiredArgsConstructor
public class QuestionController {

    private final QuestionService questionService;
    private final IdempotentUtil idempotentUtil;

    /**
     * 1. AI 生成面试题（生成 + 自动入库）
     * <p>
     * POST /api/question/generate
     * <p>
     * 请求体：
     * <pre>
     * {
     *   "positionName": "Java后端开发工程师",
     *   "workYear": "3-5年",
     *   "level": "中级",
     *   "questionType": "简答题",
     *   "questionNum": 3
     * }
     * </pre>
     * 响应：
     * <pre>
     * {
     *   "code": 200,
     *   "message": "成功生成 3 道面试题",
     *   "data": [
     *     {
     *       "id": 1,
     *       "jobTitle": "Java后端开发工程师",
     *       "title": "请解释JVM内存模型",
     *       "content": "...",
     *       "answer": "...",
     *       "questionType": "short-answer",
     *       "tags": "JVM,内存模型",
     *       "createTime": "2026-07-22 10:00:00"
     *     }
     *   ]
     * }
     * </pre>
     */
    @PostMapping("/generate")
    public Result<List<QuestionRespDTO>> generate(
            @RequestParam Long userId,
            @Valid @RequestBody QuestionGenerateReqDTO req) {

        // 防重校验：同一用户 5 秒内相同参数只允许一次
        String dupKey = idempotentUtil.buildKey(userId, "generate", req);
        if (idempotentUtil.isDuplicate(dupKey)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "操作太频繁，请稍后重试");
        }

        log.info("用户 {} 请求生成面试题: {}", userId, req);
        List<QuestionRespDTO> questions = questionService.generateQuestions(userId, req);
        return Result.success("成功生成 " + questions.size() + " 道面试题", questions);
    }

    /**
     * 2. 分页查询我的历史试题
     * <p>
     * GET /api/question/page?pageNum=1&pageSize=10&jobTitle=Java&difficulty=medium
     * <p>
     * 响应：
     * <pre>
     * {
     *   "code": 200,
     *   "message": "操作成功",
     *   "data": {
     *     "total": 50,
     *     "pageNum": 1,
     *     "pageSize": 10,
     *     "list": [
     *       {
     *         "id": 1,
     *         "jobTitle": "Java后端开发工程师",
     *         "yearsOfExp": "3-5年",
     *         "difficulty": "medium",
     *         "questionType": "short-answer",
     *         "title": "请解释JVM内存模型",
     *         "tags": "JVM,内存模型",
     *         "createTime": "2026-07-22 10:00:00"
     *       }
     *     ]
     *   }
     * }
     * </pre>
     */
    @GetMapping("/page")
    public Result<PageRespDTO<QuestionPageItemDTO>> page(
            @RequestParam Long userId,
            @Valid QuestionPageReqDTO req) {

        log.info("用户 {} 查询试题列表: {}", userId, req);
        PageRespDTO<QuestionPageItemDTO> page = questionService.pageMyQuestions(userId, req);
        return Result.success(page);
    }

    /**
     * 3. 根据 ID 查询试题详情
     * <p>
     * GET /api/question/{id}?userId=1
     * <p>
     * 响应：
     * <pre>
     * {
     *   "code": 200,
     *   "message": "操作成功",
     *   "data": {
     *     "id": 1,
     *     "jobTitle": "Java后端开发工程师",
     *     "yearsOfExp": "3-5年",
     *     "difficulty": "medium",
     *     "questionType": "short-answer",
     *     "title": "请解释JVM内存模型",
     *     "content": "请详细解释Java虚拟机内存模型中各个区域的作用",
     *     "answer": "JVM内存模型分为...",
     *     "tags": "JVM,内存模型",
     *     "createTime": "2026-07-22 10:00:00"
     *   }
     * }
     * </pre>
     */
    @GetMapping("/{id}")
    public Result<QuestionRespDTO> detail(
            @PathVariable Long id,
            @RequestParam Long userId) {

        log.info("用户 {} 查询试题详情: id={}", userId, id);
        QuestionRespDTO detail = questionService.getQuestionDetail(id, userId);
        return Result.success(detail);
    }
}
