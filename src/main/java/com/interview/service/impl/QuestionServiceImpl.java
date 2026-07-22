package com.interview.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.interview.common.exception.BusinessException;
import com.interview.common.result.ResultCode;
import com.interview.config.CozeProperties;
import com.interview.dto.coze.CozeChatRequestDTO;
import com.interview.dto.coze.CozeQuestionResultDTO;
import com.interview.dto.coze.CozeQuestionResultDTO.QuestionItem;
import com.interview.dto.common.PageRespDTO;
import com.interview.dto.question.*;
import com.interview.entity.InterviewQuestion;
import com.interview.mapper.InterviewQuestionMapper;
import com.interview.service.QuestionService;
import com.interview.util.CozeApiUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 面试题业务 Service 实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionServiceImpl implements QuestionService {

    private final CozeApiUtil cozeApiUtil;
    private final CozeProperties cozeProperties;
    private final InterviewQuestionMapper questionMapper;

    // ===================== 1. AI 生成 + 入库 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<QuestionRespDTO> generateQuestions(Long userId, QuestionGenerateReqDTO req) {
        String prompt = buildPrompt(req);

        CozeChatRequestDTO cozeRequest = CozeChatRequestDTO.builder()
                .botId(cozeProperties.getBotId())
                .userId(String.valueOf(userId))
                .query(prompt)
                .stream(false)
                .build();

        String responseContent = cozeApiUtil.callCozeChat(cozeRequest);
        List<QuestionRespDTO> questions = parseQuestions(responseContent, req, userId);

        if (questions.isEmpty()) {
            log.warn("AI 未生成有效试题，原始响应: {}", responseContent);
            throw new BusinessException(ResultCode.COZE_API_ERROR, "AI 未能生成有效试题，请调整参数后重试");
        }

        log.info("成功生成 {} 道面试题", questions.size());
        return questions;
    }

    // ===================== 2. 分页查询我的历史试题 =====================

    @Override
    public PageRespDTO<QuestionPageItemDTO> pageMyQuestions(Long userId, QuestionPageReqDTO req) {
        // 1. 构造查询条件
        LambdaQueryWrapper<InterviewQuestion> wrapper = new LambdaQueryWrapper<InterviewQuestion>()
                .eq(InterviewQuestion::getUserId, userId)
                .eq(InterviewQuestion::getIsDeleted, 0)
                .orderByDesc(InterviewQuestion::getCreateTime);

        // 可选筛选条件
        if (StrUtil.isNotBlank(req.getJobTitle())) {
            wrapper.like(InterviewQuestion::getJobTitle, req.getJobTitle());
        }
        if (StrUtil.isNotBlank(req.getDifficulty())) {
            wrapper.eq(InterviewQuestion::getDifficulty, req.getDifficulty());
        }

        // 2. 执行分页查询（不查 content / answer 字段，减少传输）
        Page<InterviewQuestion> page = questionMapper.selectPage(
                new Page<>(req.getPageNum(), req.getPageSize()),
                wrapper
        );

        // 3. 转换为 DTO（过滤掉 content / answer）
        List<QuestionPageItemDTO> list = page.getRecords().stream()
                .map(QuestionPageItemDTO::fromEntity)
                .collect(Collectors.toList());

        return PageRespDTO.of(page, list);
    }

    // ===================== 3. 根据 ID 查询详情 =====================

    @Override
    public QuestionRespDTO getQuestionDetail(Long id, Long userId) {
        InterviewQuestion entity = questionMapper.selectById(id);

        if (entity == null || entity.getIsDeleted() == 1) {
            throw new BusinessException(ResultCode.QUESTION_NOT_FOUND);
        }

        // 归属校验：只能查看自己的试题
        if (!entity.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权查看该试题");
        }

        return QuestionRespDTO.fromEntity(entity);
    }

    // ===================== 私有工具方法 =====================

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

    private List<QuestionRespDTO> parseQuestions(String responseContent, QuestionGenerateReqDTO req, Long userId) {
        List<QuestionRespDTO> resultList = new ArrayList<>();

        try {
            CozeQuestionResultDTO result = JSONUtil.toBean(responseContent, CozeQuestionResultDTO.class);

            if (result == null || result.getQuestions() == null || result.getQuestions().isEmpty()) {
                log.warn("解析结果为空");
                return resultList;
            }

            String generateParams = JSONUtil.toJsonStr(req);

            for (QuestionItem item : result.getQuestions()) {
                if (StrUtil.isBlank(item.getTitle())) {
                    log.warn("跳过无标题的题目项: {}", item);
                    continue;
                }

                InterviewQuestion entity = new InterviewQuestion();
                entity.setUserId(userId);
                entity.setJobTitle(req.getPositionName());
                entity.setYearsOfExp(req.getWorkYear());
                entity.setDifficulty(mapLevel(req.getLevel()));
                entity.setQuestionType(mapType(item.getQuestionType()));
                entity.setTitle(item.getTitle());
                entity.setContent(item.getContent() != null ? item.getContent() : "");
                entity.setAnswer(item.getAnswer() != null ? item.getAnswer() : "");
                entity.setTags(item.getTags() != null ? item.getTags() : "");
                entity.setGenerateParams(generateParams);
                entity.setStatus(1);

                // 逐个插入（便于获取自增 ID 并返回）
                questionMapper.insert(entity);
                resultList.add(QuestionRespDTO.fromEntity(entity));
            }

            log.info("成功入库 {} 条试题", resultList.size());

        } catch (Exception e) {
            log.error("解析 AI 返回 JSON 失败: {}", responseContent, e);
            throw new BusinessException(ResultCode.COZE_API_ERROR, "AI 返回数据格式异常，请重新生成");
        }

        return resultList;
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
