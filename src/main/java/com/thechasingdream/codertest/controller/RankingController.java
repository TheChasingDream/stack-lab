package com.thechasingdream.codertest.controller;

import com.thechasingdream.codertest.model.vo.BaseResponse;
import com.thechasingdream.codertest.model.vo.ResultUtils;
import com.thechasingdream.codertest.model.vo.UserRankingVO;
import com.thechasingdream.codertest.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 排行榜接口
 */
@RestController
@RequestMapping("/ranking")
@Tag(name = "排行榜接口")
public class RankingController {

    @Resource
    private UserService userService;

    @GetMapping("/salary")
    @Operation(summary = "获取薪资排行榜")
    public BaseResponse<List<UserRankingVO>> getSalaryRanking(@RequestParam(defaultValue = "30") int limit) {
        if (limit > 100) {
            limit = 100;
        }
        if (limit < 1) {
            limit = 30;
        }
        List<UserRankingVO> rankingList = userService.getSalaryRanking(limit);
        return ResultUtils.success(rankingList);
    }
}
