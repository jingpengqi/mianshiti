package com.interview.service.impl;

import cn.hutool.json.JSONUtil;
import com.interview.common.exception.BusinessException;
import com.interview.common.result.ResultCode;
import com.interview.dto.question.QuestionGenerateReqDTO;
import com.interview.dto.question.QuestionRespDTO;
import com.interview.entity.InterviewQuestion;
import com.interview.mapper.InterviewQuestionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;
import java.util.List;

/**
 * 面试题数据库写入服务（独立 Bean，确保 @Transactional 通过 AOP 代理生效）
 *
 * 【改造原因】
 * Spring 的 @Transactional 基于 AOP 代理，同类内方法调用不经过代理，事务不生效。
 * 将 saveQuestionsToDb 提取到独立 Service Bean 中，保证 @Transactional 正确启用。
 *
 * 【事务范围】
 * 仅包裹 questionMapper.insert() 操作，事务极短，不阻塞连接池。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionDbService {

    private final InterviewQuestionMapper questionMapper;

    /**
     * 将解析后的试题批量写入数据库
     *
     * @Transactional 在此处生效（因为调用方 QuestionServiceImpl 通过依赖注入调用此方法）
     * rollbackFor = Exception.class 表示任何异常都回滚事务
     */
    @Transactional(rollbackFor = Exception.class)
    public List<QuestionRespDTO> saveQuestionsToDb(List<QuestionRespDTO> questions, Long userId, QuestionGenerateReqDTO req) {
        List<QuestionRespDTO> resultList = new ArrayList<>();
        String generateParams = JSONUtil.toJsonStr(req);

        for (int i = 0; i < questions.size(); i++) {
            QuestionRespDTO dto = questions.get(i);
            try {
                InterviewQuestion entity = new InterviewQuestion();
                entity.setUserId(userId);
                entity.setJobTitle(req.getPositionName());
                entity.setYearsOfExp(req.getWorkYear());
                entity.setDifficulty(mapLevel(req.getLevel()));
                entity.setQuestionType(dto.getQuestionType());
                entity.setTitle(dto.getTitle());
                entity.setContent(dto.getContent() != null ? dto.getContent() : "");
                entity.setAnswer(dto.getAnswer() != null ? dto.getAnswer() : "");
                entity.setTags(dto.getTags() != null ? dto.getTags() : "");
                entity.setGenerateParams(generateParams);
                entity.setStatus(1);

                questionMapper.insert(entity);

                resultList.add(QuestionRespDTO.fromEntity(entity));

            } catch (DataIntegrityViolationException e) {
                // 数据完整性违反（字段超长、非空字段缺失、唯一键冲突）
                log.error("第{}题入库违反数据完整性约束, title={}, cause={}", i + 1, dto.getTitle(), e.getMostSpecificCause().getMessage(), e);
                String constraintMsg = extractConstraintMessage(e);
                throw new BusinessException(ResultCode.DATABASE_ERROR,
                        "第 " + (i + 1) + " 题保存失败（数据格式不合法: " + constraintMsg + "），请重新生成");

            } catch (BadSqlGrammarException e) {
                // SQL 语法错误（表不存在、字段名不匹配）
                log.error("第{}题入库SQL语法错误, title={}, sql={}", i + 1, dto.getTitle(), e.getSql(), e);
                throw new BusinessException(ResultCode.DATABASE_ERROR,
                        "试题保存失败（SQL 语法错误），请联系管理员检查数据库表结构");

            } catch (Exception e) {
                // 其他数据库异常（连接断开、事务超时等）
                log.error("第{}题入库异常, title={}", i + 1, dto.getTitle(), e);
                throw new BusinessException(ResultCode.DATABASE_ERROR,
                        "试题保存失败（" + classifyDbError(e) + "），请稍后重试");
            }
        }

        log.info("成功入库 {} 条试题", resultList.size());
        return resultList;
    }

    // ==================== 私有工具 ====================

    private String mapLevel(String level) {
        if (level == null) return "medium";
        return switch (level) {
            case "初级" -> "easy";
            case "中级" -> "medium";
            case "高级" -> "hard";
            default -> level;
        };
    }

    /**
     * 从 DataIntegrityViolationException 中提取友好的约束违反说明
     */
    private String extractConstraintMessage(DataIntegrityViolationException e) {
        String msg = e.getMostSpecificCause() != null ? e.getMostSpecificCause().getMessage() : "";
        if (msg.contains("Data truncation") || msg.contains("too long") || msg.contains("too large")) {
            return "字段值超过长度限制";
        }
        if (msg.contains("cannot be null")) {
            return "必要字段缺失";
        }
        if (msg.contains("Duplicate entry")) {
            return "数据重复";
        }
        if (msg.contains("Out of range")) {
            return "数值超出范围";
        }
        return "字段格式错误";
    }

    /**
     * 对通用 Exception 分类，返回中文描述
     */
    private String classifyDbError(Exception e) {
        String msg = e.getMessage();
        if (msg == null) return "未知数据库错误";

        if (msg.contains("CommunicationsException") || msg.contains("Communications link failure")
                || msg.contains("Connection refused") || msg.contains("No route to host")) {
            return "数据库连接断开";
        }
        if (msg.contains("Timeout") || msg.contains("timeout") || msg.contains("waiting for lock")) {
            return "数据库操作超时";
        }
        if (msg.contains("Deadlock") || msg.contains("deadlock")) {
            return "数据库死锁";
        }
        if (msg.contains("Transaction") && msg.contains("rollback")) {
            return "事务回滚";
        }
        if (msg.contains("Lock") && msg.contains("acquire")) {
            return "数据库锁等待超时";
        }
        return "数据库异常";
    }
}
