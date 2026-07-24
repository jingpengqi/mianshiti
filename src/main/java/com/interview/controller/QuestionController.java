package com.interview.controller;

import com.interview.common.exception.BusinessException;
import com.interview.common.result.Result;
import com.interview.common.result.ResultCode;
import com.interview.dto.ai.ModelInfoDTO;
import com.interview.dto.common.PageRespDTO;
import com.interview.dto.question.*;
import com.interview.service.AiModelService;
import com.interview.service.QuestionService;
import com.interview.util.IdempotentUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 面试题 Controller
 *
 * 【改造说明】
 * 1. 新增 GET /api/question/models 接口，返回可用大模型列表
 * 2. generate 接口入参 QuestionGenerateReqDTO 已含 modelId 字段
 */
@Slf4j
@RestController
@RequestMapping("/api/question")
@RequiredArgsConstructor
public class QuestionController {

    private final QuestionService questionService;
    private final AiModelService aiModelService;
    private final IdempotentUtil idempotentUtil;

    /**
     * 0. 获取可用 AI 模型列表（供前端下拉框使用）
     * <p>
     * GET /api/question/models
     */
    @GetMapping("/models")
    public Result<List<ModelInfoDTO>> getModelList() {
        List<ModelInfoDTO> models = aiModelService.getAvailableModels();
        return Result.success(models);
    }

    /**
     * 1. AI 生成面试题（生成 + 自动入库）
     * <p>
     * POST /api/question/generate
     * <p>
     * 请求体新增 modelId 字段，用户选择使用的 AI 模型。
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

        log.info("用户 {} 请求生成面试题, 使用模型: {}, 参数: {}", userId, req.getModelId(), req);
        List<QuestionRespDTO> questions = questionService.generateQuestions(userId, req);
        return Result.success("成功生成 " + questions.size() + " 道面试题", questions);
    }

    /**
     * 2. 分页查询我的历史试题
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
