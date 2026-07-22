package com.interview.service;

import com.interview.dto.common.PageRespDTO;
import com.interview.dto.question.*;

import java.util.List;

/**
 * 面试题业务 Service 接口
 */
public interface QuestionService {

    /**
     * AI 生成面试题（生成 + 自动入库）
     *
     * @param userId 当前用户 ID
     * @param req    生成参数
     * @return 生成的试题列表
     */
    List<QuestionRespDTO> generateQuestions(Long userId, QuestionGenerateReqDTO req);

    /**
     * 分页查询我的历史试题
     *
     * @param userId 当前用户 ID
     * @param req    分页 + 筛选参数
     * @return 分页结果
     */
    PageRespDTO<QuestionPageItemDTO> pageMyQuestions(Long userId, QuestionPageReqDTO req);

    /**
     * 根据 ID 查询试题详情
     *
     * @param id         试题 ID
     * @param userId     当前用户 ID（用于归属校验）
     * @return 试题详情
     */
    QuestionRespDTO getQuestionDetail(Long id, Long userId);
}
