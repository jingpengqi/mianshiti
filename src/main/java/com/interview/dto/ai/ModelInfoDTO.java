package com.interview.dto.ai;

import com.interview.config.AiModelProperties.AiModelConfig;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 模型信息 DTO（返回给前端下拉框使用）
 *
 * 【安全说明】不返回 apiKey，避免密钥泄露。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModelInfoDTO {

    /** 模型唯一标识 */
    private String id;

    /** 模型展示名称 */
    private String name;

    /**
     * 从配置对象转换为 DTO
     */
    public static ModelInfoDTO fromConfig(AiModelConfig config) {
        return ModelInfoDTO.builder()
                .id(config.getId())
                .name(config.getName())
                .build();
    }
}
