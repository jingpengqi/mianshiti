package com.interview.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.interview.common.exception.BusinessException;
import com.interview.common.result.ResultCode;
import com.interview.dto.common.PageRespDTO;
import com.interview.dto.favorite.FavoritePageItemDTO;
import com.interview.dto.favorite.FavoritePageReqDTO;
import com.interview.entity.InterviewQuestion;
import com.interview.entity.QuestionFavorite;
import com.interview.mapper.InterviewQuestionMapper;
import com.interview.mapper.QuestionFavoriteMapper;
import com.interview.service.QuestionFavoriteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 试题收藏 Service 实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionFavoriteServiceImpl
        extends ServiceImpl<QuestionFavoriteMapper, QuestionFavorite>
        implements QuestionFavoriteService {

    private final InterviewQuestionMapper questionMapper;

    // ===================== 4. 收藏 / 取消收藏 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean toggleFavorite(Long userId, Long questionId) {
        // 1. 检查试题是否存在且未删除
        InterviewQuestion question = questionMapper.selectById(questionId);
        if (question == null || question.getIsDeleted() == 1) {
            throw new BusinessException(ResultCode.QUESTION_NOT_FOUND);
        }

        // 2. 查询现有收藏记录（含逻辑已删的）
        LambdaQueryWrapper<QuestionFavorite> wrapper = new LambdaQueryWrapper<QuestionFavorite>()
                .eq(QuestionFavorite::getUserId, userId)
                .eq(QuestionFavorite::getQuestionId, questionId);

        QuestionFavorite existing = baseMapper.selectOne(wrapper);

        if (existing == null) {
            // ----- 未收藏 → 新增收藏 -----
            QuestionFavorite favorite = new QuestionFavorite();
            favorite.setUserId(userId);
            favorite.setQuestionId(questionId);
            baseMapper.insert(favorite);
            log.info("用户 {} 收藏试题 {}", userId, questionId);
            return true;

        } else if (existing.getIsDeleted() == 1) {
            // ----- 曾收藏但已取消 → 恢复收藏 -----
            existing.setIsDeleted(0);
            baseMapper.updateById(existing);
            log.info("用户 {} 重新收藏试题 {}", userId, questionId);
            return true;

        } else {
            // ----- 已收藏 → 取消收藏（逻辑删除） -----
            baseMapper.deleteById(existing.getId());
            // 注：deleteById 在 MyBatis-Plus 逻辑删除配置下会执行 UPDATE SET is_deleted=1
            log.info("用户 {} 取消收藏试题 {}", userId, questionId);
            return false;
        }
    }

    // ===================== 5. 分页查询收藏列表 =====================

    @Override
    public PageRespDTO<FavoritePageItemDTO> pageFavorites(Long userId, FavoritePageReqDTO req) {
        // 1. 分页查询收藏记录
        Page<QuestionFavorite> favPage = baseMapper.selectPage(
                new Page<>(req.getPageNum(), req.getPageSize()),
                new LambdaQueryWrapper<QuestionFavorite>()
                        .eq(QuestionFavorite::getUserId, userId)
                        .eq(QuestionFavorite::getIsDeleted, 0)
                        .orderByDesc(QuestionFavorite::getCreateTime)
        );

        List<QuestionFavorite> favRecords = favPage.getRecords();
        if (favRecords.isEmpty()) {
            return PageRespDTO.of(favPage, new ArrayList<>());
        }

        // 2. 批量查询关联的试题信息
        Set<Long> questionIds = favRecords.stream()
                .map(QuestionFavorite::getQuestionId)
                .collect(Collectors.toSet());

        Map<Long, InterviewQuestion> questionMap = questionMapper.selectBatchIds(questionIds)
                .stream()
                .collect(Collectors.toMap(InterviewQuestion::getId, q -> q, (a, b) -> a));

        // 3. 组装 DTO
        List<FavoritePageItemDTO> list = favRecords.stream()
                .map(fav -> {
                    InterviewQuestion q = questionMap.get(fav.getQuestionId());
                    if (q == null) return null;

                    return FavoritePageItemDTO.builder()
                            .id(fav.getId())
                            .questionId(fav.getQuestionId())
                            .jobTitle(q.getJobTitle())
                            .difficulty(q.getDifficulty())
                            .title(q.getTitle())
                            .questionType(q.getQuestionType())
                            .tags(q.getTags())
                            .createTime(fav.getCreateTime())
                            .build();
                })
                .filter(item -> item != null)
                .collect(Collectors.toList());

        return PageRespDTO.of(favPage, list);
    }
}
