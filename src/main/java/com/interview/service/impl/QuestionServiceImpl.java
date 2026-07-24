package com.interview.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.common.exception.BusinessException;
import com.interview.common.result.ResultCode;
import com.interview.dto.coze.CozeQuestionResultDTO;
import com.interview.dto.coze.CozeQuestionResultDTO.QuestionItem;
import com.interview.dto.common.PageRespDTO;
import com.interview.dto.question.*;
import com.interview.entity.InterviewQuestion;
import com.interview.mapper.InterviewQuestionMapper;
import com.interview.service.AiModelService;
import com.interview.service.QuestionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 面试题业务 Service 实现
 *
 * 【事务设计】
 * - generateQuestions()：无 @Transactional，仅编排 AI 调用 + 解析 + 校验
 * - DB 写入委托给 QuestionDbService.saveQuestionsToDb()：独立 Bean，@Transactional 正确生效
 *
 * 【改造点】
 * 1. @Transactional 移至独立 Bean QuestionDbService，修复同类自调用事务失效问题
 * 2. 新增 validateAiResponse() 前置校验，非法数据提前抛出，不进入入库
 * 3. 入库异常分类打印完整堆栈，区分 SQL 错误/连接断开/字段违法
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionServiceImpl implements QuestionService {

    private final AiModelService aiModelService;
    /** 独立事务 Bean（修复 @Transactional 同类调用失效） */
    private final QuestionDbService questionDbService;
    private final InterviewQuestionMapper questionMapper;
    /** Jackson ObjectMapper，用于 JSON 解析容错兜底 */
    private final ObjectMapper objectMapper;

    // ===================== 1. AI 生成 + 入库 =====================

    @Override
    public List<QuestionRespDTO> generateQuestions(Long userId, QuestionGenerateReqDTO req) {
        long startTime = System.currentTimeMillis();
        log.info("开始调用 AI 生成试题, userId={}, modelId={}, 参数: {}",
                userId, req.getModelId(), JSONUtil.toJsonStr(req));

        // ===== 1. 构建 Prompt（无事务） =====
        String prompt = buildPrompt(req);
        log.info("Prompt 长度: {} 字符", prompt.length());

        // ===== 2. AI 远程调用（无事务，不占用数据库连接） =====
        String responseContent;
        try {
            responseContent = aiModelService.callModel(req.getModelId(), prompt, userId);
        } catch (BusinessException e) {
            long cost = System.currentTimeMillis() - startTime;
            log.warn("AI 调用失败, 已耗时={}ms, code={}, msg={}", cost, e.getCode(), e.getMessage());
            throw e;
        }

        long aiCost = System.currentTimeMillis() - startTime;
        log.info("AI 调用完成, 耗时={}ms, 响应长度={}字符", aiCost, responseContent.length());

        // ===== 3. JSON 解析（无事务） =====
        List<QuestionRespDTO> questions = parseQuestions(responseContent, req, userId);

        if (questions.isEmpty()) {
            log.warn("AI 未生成有效试题，原始响应: {}", responseContent);
            throw new BusinessException(ResultCode.AI_API_ERROR, "AI 未能生成有效试题，请调整参数后重试");
        }

        // ===== 3.5 新增：AI 返回数据前置校验 =====
        // 在进入事务前校验每个字段，非法数据直接抛出，避免进入入库流程
        // 【修改原因 v2】传入原始响应内容，校验失败时打印原文方便排查
        validateAiResponseData(questions, responseContent);

        // ===== 4. DB 批量写入（委托给独立事务 Bean） =====
        List<QuestionRespDTO> savedQuestions = questionDbService.saveQuestionsToDb(questions, userId, req);

        log.info("成功生成 {} 道面试题, 总耗时={}ms", savedQuestions.size(), System.currentTimeMillis() - startTime);
        return savedQuestions;
    }

    // ===================== 2. 分页查询历史试题 =====================

    @Override
    public PageRespDTO<QuestionPageItemDTO> pageMyQuestions(Long userId, QuestionPageReqDTO req) {
        LambdaQueryWrapper<InterviewQuestion> wrapper = new LambdaQueryWrapper<InterviewQuestion>()
                .eq(InterviewQuestion::getUserId, userId)
                .eq(InterviewQuestion::getIsDeleted, 0)
                .orderByDesc(InterviewQuestion::getCreateTime);

        if (StrUtil.isNotBlank(req.getJobTitle())) {
            wrapper.like(InterviewQuestion::getJobTitle, req.getJobTitle());
        }
        if (StrUtil.isNotBlank(req.getDifficulty())) {
            wrapper.eq(InterviewQuestion::getDifficulty, req.getDifficulty());
        }

        Page<InterviewQuestion> page = questionMapper.selectPage(
                new Page<>(req.getPageNum(), req.getPageSize()),
                wrapper
        );

        List<QuestionPageItemDTO> list = page.getRecords().stream()
                .map(QuestionPageItemDTO::fromEntity)
                .collect(Collectors.toList());

        return PageRespDTO.of(page, list);
    }

    // ===================== 3. 查询详情 =====================

    @Override
    public QuestionRespDTO getQuestionDetail(Long id, Long userId) {
        InterviewQuestion entity = questionMapper.selectById(id);

        if (entity == null || entity.getIsDeleted() == 1) {
            throw new BusinessException(ResultCode.QUESTION_NOT_FOUND);
        }

        if (!entity.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权查看该试题");
        }

        return QuestionRespDTO.fromEntity(entity);
    }

    // ===================== 私有工具方法 =====================

    /**
     * 【新增】AI 返回数据前置校验
     * <p>
     * 在进入数据库事务前，逐字段检查合法性。
     * 非法数据早发现、早抛出，不进入库流程。
     *
     * @param questions       AI 解析后的试题列表
     * @param originalContent AI 原始返回内容（校验失败时打印原文方便排查）
     */
    private void validateAiResponseData(List<QuestionRespDTO> questions, String originalContent) {
        for (int i = 0; i < questions.size(); i++) {
            QuestionRespDTO dto = questions.get(i);
            List<String> errors = new ArrayList<>();

            // 必填字段校验
            if (StrUtil.isBlank(dto.getTitle())) {
                errors.add("题目标题");
            }
            if (StrUtil.isBlank(dto.getQuestionType())) {
                errors.add("题型");
            }

            // 字段长度预估（MySQL varchar 通常 500-2000 字）
            if (dto.getTitle() != null && dto.getTitle().length() > 500) {
                errors.add("标题超长(>" + dto.getTitle().length() + "字)");
            }
            if (dto.getContent() != null && dto.getContent().length() > 65535) {
                errors.add("题目内容超长(>" + dto.getContent().length() + "字)");
            }
            if (dto.getAnswer() != null && dto.getAnswer().length() > 65535) {
                errors.add("答案超长(>" + dto.getAnswer().length() + "字)");
            }

            if (!errors.isEmpty()) {
                // 【修改原因 v2】打印 AI 原始响应原文，方便排查格式错乱原因
                log.error("===== AI 返回数据校验不通过（第{}题），错误: {} =====", i + 1, String.join(", ", errors));
                log.error("第{}题数据: title={}, type={}", i + 1, dto.getTitle(), dto.getQuestionType());
                log.error("AI 原始响应全文:\n{}", originalContent);
                log.error("=============================================");
                throw new BusinessException(ResultCode.AI_API_ERROR,
                        "AI 返回的第 " + (i + 1) + " 道题数据不合法（" + String.join(", ", errors) + "），请调整参数后重新生成");
            }
        }
        log.info("AI 返回数据前置校验通过，共 {} 道题", questions.size());
    }

    /** 构建 Prompt 提示词 */
    private String buildPrompt(QuestionGenerateReqDTO req) {
        return StrUtil.format("""
                你是一位资深技术面试官，请根据以下要求生成面试题：

                岗位名称：{}
                工作年限：{}
                难度级别：{}
                题目类型：{}
                题目数量：{}

                【重要约束】
                1. 请严格按照下面的 JSON 格式返回结果，不要包含任何 Markdown 标记、代码块包裹或额外说明文字。
                2. 题目内容要求贴合实际工作场景，考察核心知识。
                3. 选择题需在 content 中给出 A/B/C/D 四个选项。
                4. 编程题需在 content 中给出题目描述，在 answer 中给出参考代码和解析。
                5. tags 字段用逗号分隔相关技术标签。

                返回格式：
                {"questions":[{"title":"题目标题","content":"题目详细内容（选择题包含选项）","answer":"参考答案与解析","questionType":"{}","tags":"标签1,标签2"}]}
                """,
                req.getPositionName(),
                req.getWorkYear(),
                req.getLevel(),
                req.getQuestionType(),
                req.getQuestionNum(),
                req.getQuestionType()
        );
    }

    /**
     * 解析 AI 返回的 JSON 字符串为试题列表
     *
     * 【改造说明】
     * 1. 先用正则提取纯 JSON 主体（去 markdown、去前缀文本）
     * 2. 两种解析引擎兜底：Hutool JSONUtil → Jackson ObjectMapper
     * 3. 任一解析成功即继续，全部失败才抛异常
     * 4. 解析失败时打印完整的 AI 原始返回日志，方便排查格式错乱原因
     */
    private List<QuestionRespDTO> parseQuestions(String responseContent, QuestionGenerateReqDTO req, Long userId) {
        // ===== Step 1：提取纯 JSON 字符串 =====
        String jsonStr = extractCleanJson(responseContent);

        // ===== Step 2：多引擎解析兜底 =====
        CozeQuestionResultDTO result = null;
        List<String> parseErrors = new ArrayList<>();

        // 尝试引擎1：Hutool JSONUtil
        try {
            result = JSONUtil.toBean(jsonStr, CozeQuestionResultDTO.class);
            log.info("Hutool JSONUtil 解析成功");
        } catch (Exception e1) {
            parseErrors.add("Hutool: " + e1.getMessage());
            // 尝试引擎2：Jackson ObjectMapper（处理某些 Hutool 不兼容的 JSON 格式）
            try {
                result = objectMapper.readValue(jsonStr, CozeQuestionResultDTO.class);
                log.info("Jackson ObjectMapper 解析成功（Hutool 失败）");
            } catch (Exception e2) {
                parseErrors.add("Jackson: " + e2.getMessage());
            }
        }

        // ===== Step 3：解析结果校验 =====
        if (result == null || result.getQuestions() == null || result.getQuestions().isEmpty()) {
            log.error("===== AI 返回 JSON 解析失败（原始响应全文） =====");
            log.error("AI 原始响应（{}字符）:\n{}", responseContent.length(), responseContent);
            log.error("清洗后 JSON（{}字符）:\n{}", jsonStr.length(), jsonStr);
            log.error("解析错误详情: {}", String.join(" | ", parseErrors));
            log.error("==============================================");
            throw new BusinessException(ResultCode.AI_API_ERROR,
                    "AI 返回数据格式异常，请重新生成（原始响应已记录日志）");
        }

        // ===== Step 4：逐项转换 =====
        List<QuestionRespDTO> resultList = new ArrayList<>();
        for (QuestionItem item : result.getQuestions()) {
            if (StrUtil.isBlank(item.getTitle())) {
                log.warn("跳过无标题的题目项: {}", item);
                continue;
            }

            QuestionRespDTO dto = QuestionRespDTO.builder()
                    .jobTitle(req.getPositionName())
                    .yearsOfExp(req.getWorkYear())
                    .difficulty(mapLevel(req.getLevel()))
                    .questionType(mapType(item.getQuestionType()))
                    .title(item.getTitle())
                    .content(item.getContent() != null ? item.getContent() : "")
                    .answer(item.getAnswer() != null ? item.getAnswer() : "")
                    .tags(item.getTags() != null ? item.getTags() : "")
                    .build();

            resultList.add(dto);
        }

        log.info("JSON 解析完成，共 {} 道题", resultList.size());
        return resultList;
    }

    /**
     * 【新增】从 AI 原始返回中提取纯净 JSON 字符串
     * <p>
     * 处理策略：
     * 1. 优先通过定位第一个 { 和最后一个 } 截取 JSON 主体，不修改内部任何内容
     * 2. 如果直接定位失败，再尝试移除 ``` 标记后重试
     * 3. 不再进行 replace("\\\"", "\"") 操作（会破坏合法 JSON 转义）
     *
     * 【修改原因 v2】
     * - 原实现的 replaceAll 会破坏 JSON 内部代码块（如编程题 answer 中的 ```）
     * - 原实现的 replace("\\\"", "\"") 会破坏 JSON 中合法的转义双引号
     */
    private String extractCleanJson(String raw) {
        if (StrUtil.isBlank(raw)) return raw;

        String cleaned = raw.trim();

        // 1. 【修改 v2】优先直接定位 JSON 对象边界截取（不修改内部任何内容）
        int jsonStart = cleaned.indexOf('{');
        int jsonEnd = cleaned.lastIndexOf('}');
        if (jsonStart != -1 && jsonEnd != -1 && jsonEnd > jsonStart) {
            return cleaned.substring(jsonStart, jsonEnd + 1).trim();
        }

        // 2. 【兜底 v2】如果找不到完整 {}，尝试移除 ``` 标记后再定位
        String withoutCodeFence = cleaned.replaceAll("(?s)```[\\w]*\\s*", "").trim();
        jsonStart = withoutCodeFence.indexOf('{');
        jsonEnd = withoutCodeFence.lastIndexOf('}');
        if (jsonStart != -1 && jsonEnd != -1 && jsonEnd > jsonStart) {
            return withoutCodeFence.substring(jsonStart, jsonEnd + 1).trim();
        }

        // 3. 【兜底 v2】实在无法提取，返回原始内容让解析器自行尝试
        if (StrUtil.isBlank(cleaned)) {
            cleaned = raw;
        }
        return cleaned.trim();
    }

    private String mapLevel(String level) {
        if (level == null) return "medium";
        return switch (level) {
            case "初级" -> "easy";
            case "中级" -> "medium";
            case "高级" -> "hard";
            default -> level;
        };
    }

    private String mapType(String type) {
        if (type == null) return "short-answer";
        return switch (type) {
            case "选择题" -> "multiple-choice";
            case "简答题" -> "short-answer";
            case "编程题" -> "coding";
            case "场景题" -> "scenario";
            default -> type;
        };
    }
}
