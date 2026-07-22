package com.interview.dto.question;

import com.interview.entity.InterviewQuestion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 试题分页列表项 DTO（轻量，不包含 content / answer）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionPageItemDTO {

    private Long id;
    private String jobTitle;
    private String yearsOfExp;
    private String difficulty;
    private String questionType;
    private String title;
    private String tags;
    private LocalDateTime createTime;

    public static QuestionPageItemDTO fromEntity(InterviewQuestion entity) {
        return QuestionPageItemDTO.builder()
                .id(entity.getId())
                .jobTitle(entity.getJobTitle())
                .yearsOfExp(entity.getYearsOfExp())
                .difficulty(entity.getDifficulty())
                .questionType(entity.getQuestionType())
                .title(entity.getTitle())
                .tags(entity.getTags())
                .createTime(entity.getCreateTime())
                .build();
    }
}
