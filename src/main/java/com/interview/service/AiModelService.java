package com.interview.service;

import com.interview.dto.ai.ModelInfoDTO;

import java.util.List;

/**
 * AI 大模型调用服务接口
 *
 * 【改造原因】
 * 替代原有的 CozeApiUtil 单模型调用，支持前端动态选择模型。
 */
public interface AiModelService {

    /**
     * 调用指定大模型生成内容
     *
     * @param modelId 模型标识（前端下拉选择）
     * @param prompt  提示词
     * @param userId  用户 ID
     * @return AI 返回的文本内容
     */
    String callModel(String modelId, String prompt, Long userId);

    /**
     * 获取所有可用模型列表（供前端下拉框渲染）
     *
     * @return 模型列表（不包含 apiKey 等敏感信息）
     */
    List<ModelInfoDTO> getAvailableModels();
}
