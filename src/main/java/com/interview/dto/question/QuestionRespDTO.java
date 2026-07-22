package com.interview.dto.question;

import com.interview.entity.InterviewQuestion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 试题响应 DTO（后端 → 前端）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionRespDTO {

    private Long id;
    private String jobTitle;
    private String yearsOfExp;
    private String difficulty;
    private String questionType;
    private String title;
    private String content;
    private String answer;
    private String tags;
    private LocalDateTime createTime;

    /**
     * 从实体转换为 DTO
     */
    public static QuestionRespDTO fromEntity(InterviewQuestion entity) {
        return QuestionRespDTO.builder()
                .id(entity.getId())
                .jobTitle(entity.getJobTitle())
                .yearsOfExp(entity.getYearsOfExp())
                .difficulty(entity.getDifficulty())
                .questionType(entity.getQuestionType())
                .title(entity.getTitle())
                .content(entity.getContent())
                .answer(entity.getAnswer())
                .tags(entity.getTags())
                .createTime(entity.getCreateTime())
                .build();
    }
}
