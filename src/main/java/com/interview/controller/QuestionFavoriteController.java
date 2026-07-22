package com.interview.controller;

import com.interview.common.exception.BusinessException;
import com.interview.common.result.Result;
import com.interview.common.result.ResultCode;
import com.interview.dto.common.PageRespDTO;
import com.interview.dto.favorite.FavoritePageItemDTO;
import com.interview.dto.favorite.FavoritePageReqDTO;
import com.interview.service.QuestionFavoriteService;
import com.interview.util.IdempotentUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 试题收藏 Controller
 * <p>
 * 接口路径前缀：/api/favorite
 */
@Slf4j
@RestController
@RequestMapping("/api/favorite")
@RequiredArgsConstructor
public class QuestionFavoriteController {

    private final QuestionFavoriteService favoriteService;
    private final IdempotentUtil idempotentUtil;

    /**
     * 4. 收藏 / 取消收藏（切换操作）
     * <p>
     * POST /api/favorite/toggle?userId=1&questionId=10
     * <p>
     * 响应：
     * <pre>
     * {
     *   "code": 200,
     *   "message": "操作成功",
     *   "data": true    // true=已收藏  false=已取消收藏
     * }
     * </pre>
     */
    @PostMapping("/toggle")
    public Result<Boolean> toggle(
            @RequestParam Long userId,
            @RequestParam Long questionId) {

        // 防重校验
        String dupKey = idempotentUtil.buildKey(userId, "toggle", questionId);
        if (idempotentUtil.isDuplicate(dupKey)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "操作太频繁，请稍后重试");
        }

        log.info("用户 {} 切换收藏状态: questionId={}", userId, questionId);
        Boolean favorited = favoriteService.toggleFavorite(userId, questionId);
        String msg = favorited ? "收藏成功" : "已取消收藏";
        return Result.success(msg, favorited);
    }

    /**
     * 5. 分页查询我的收藏列表
     * <p>
     * GET /api/favorite/page?userId=1&pageNum=1&pageSize=10
     * <p>
     * 响应：
     * <pre>
     * {
     *   "code": 200,
     *   "message": "操作成功",
     *   "data": {
     *     "total": 5,
     *     "pageNum": 1,
     *     "pageSize": 10,
     *     "list": [
     *       {
     *         "id": 1,               // 收藏记录ID
     *         "questionId": 10,
     *         "jobTitle": "Java后端开发工程师",
     *         "difficulty": "medium",
     *         "title": "请解释JVM内存模型",
     *         "questionType": "short-answer",
     *         "tags": "JVM,内存模型",
     *         "createTime": "2026-07-22 10:00:00"  // 收藏时间
     *       }
     *     ]
     *   }
     * }
     * </pre>
     */
    @GetMapping("/page")
    public Result<PageRespDTO<FavoritePageItemDTO>> page(
            @RequestParam Long userId,
            @Valid FavoritePageReqDTO req) {

        log.info("用户 {} 查询收藏列表: {}", userId, req);
        PageRespDTO<FavoritePageItemDTO> page = favoriteService.pageFavorites(userId, req);
        return Result.success(page);
    }
}
