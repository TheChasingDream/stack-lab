package com.thechasingdream.codertest.controller;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.thechasingdream.codertest.model.dto.level.LevelAddRequest;
import com.thechasingdream.codertest.model.dto.level.LevelQueryRequest;
import com.thechasingdream.codertest.model.dto.level.LevelUpdateRequest;
import com.thechasingdream.codertest.model.entity.Level;
import com.thechasingdream.codertest.model.enums.LevelPriorityEnum;
import com.thechasingdream.codertest.model.vo.BaseResponse;
import com.thechasingdream.codertest.model.vo.ResultUtils;
import com.thechasingdream.codertest.service.LevelService;
import com.thechasingdream.codertest.service.UserService;
import com.thechasingdream.codertest.utils.PageUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

/**
 * 管理员接口
 */
@RestController
@RequestMapping("/admin")
@Tag(name = "管理员接口")
public class AdminController {

    @Resource
    private LevelService levelService;

    @Resource
    private UserService userService;

    @PostMapping("/level/list")
    @Operation(summary = "分页查询关卡列表")
    public BaseResponse<Page<Level>> listLevels(@RequestBody LevelQueryRequest queryRequest,
                                                HttpServletRequest request) {
        userService.checkAdminAuth(request);

        long current = PageUtils.normalizeCurrent(queryRequest.getCurrent());
        long size = PageUtils.normalizePageSize(queryRequest.getPageSize());

        QueryWrapper<Level> queryWrapper = new QueryWrapper<>();
        if (StrUtil.isNotBlank(queryRequest.getLevelName())) {
            queryWrapper.like("levelName", queryRequest.getLevelName());
        }
        if (StrUtil.isNotBlank(queryRequest.getDifficulty())) {
            queryWrapper.eq("difficulty", queryRequest.getDifficulty());
        }
        if (queryRequest.getPriority() != null) {
            queryWrapper.eq("priority", queryRequest.getPriority());
        }
        if (StrUtil.isNotBlank(queryRequest.getDirection())) {
            queryWrapper.eq("direction", queryRequest.getDirection());
        }
        queryWrapper.orderByDesc("priority", "createTime");

        Page<Level> levelPage = levelService.page(new Page<>(current, size), queryWrapper);
        return ResultUtils.success(levelPage);
    }

    @PostMapping("/level/add")
    @Operation(summary = "添加关卡")
    public BaseResponse<String> addLevel(@Valid @RequestBody LevelAddRequest addRequest,
                                         HttpServletRequest request) {
        userService.checkAdminAuth(request);

        if (StrUtil.hasBlank(addRequest.getLevelName(), addRequest.getLevelDesc(),
                addRequest.getOptions(), addRequest.getDifficulty())) {
            return ResultUtils.error(40000, "参数不能为空");
        }

        Level level = new Level();
        BeanUtils.copyProperties(addRequest, level);

        if (level.getPriority() == null) {
            level.setPriority(LevelPriorityEnum.NORMAL.getValue());
        }
        if (level.getTargetSalary() == null) {
            level.setTargetSalary(10000);
        }

        boolean result = levelService.save(level);
        if (!result) {
            return ResultUtils.error(50000, "添加关卡失败");
        }
        return ResultUtils.success(String.valueOf(level.getId()));
    }

    @PostMapping("/level/update")
    @Operation(summary = "更新关卡")
    public BaseResponse<Boolean> updateLevel(@Valid @RequestBody LevelUpdateRequest updateRequest,
                                             HttpServletRequest request) {
        userService.checkAdminAuth(request);

        if (StrUtil.isBlank(updateRequest.getId())) {
            return ResultUtils.error(40000, "关卡ID不能为空");
        }

        Level level = levelService.getById(updateRequest.getId());
        if (level == null) {
            return ResultUtils.error(40400, "关卡不存在");
        }

        BeanUtils.copyProperties(updateRequest, level);
        boolean result = levelService.updateById(level);
        return ResultUtils.success(result);
    }

    @PostMapping("/level/delete/{id}")
    @Operation(summary = "删除关卡")
    public BaseResponse<Boolean> deleteLevel(@PathVariable String id,
                                             HttpServletRequest request) {
        userService.checkAdminAuth(request);

        if (StrUtil.isBlank(id)) {
            return ResultUtils.error(40000, "关卡ID不能为空");
        }

        Level level = levelService.getById(id);
        if (level == null) {
            return ResultUtils.error(40400, "关卡不存在");
        }

        boolean result = levelService.removeById(id);
        return ResultUtils.success(result);
    }

    @PostMapping("/level/setFeatured/{id}")
    @Operation(summary = "设置关卡为精选")
    public BaseResponse<Boolean> setLevelFeatured(@PathVariable String id,
                                                  HttpServletRequest request) {
        userService.checkAdminAuth(request);

        if (StrUtil.isBlank(id)) {
            return ResultUtils.error(40000, "关卡ID不能为空");
        }

        Level level = levelService.getById(id);
        if (level == null) {
            return ResultUtils.error(40400, "关卡不存在");
        }

        level.setPriority(LevelPriorityEnum.FEATURED.getValue());
        boolean result = levelService.updateById(level);
        return ResultUtils.success(result);
    }

    @PostMapping("/level/cancelFeatured/{id}")
    @Operation(summary = "取消关卡精选")
    public BaseResponse<Boolean> cancelLevelFeatured(@PathVariable String id,
                                                     HttpServletRequest request) {
        userService.checkAdminAuth(request);

        if (StrUtil.isBlank(id)) {
            return ResultUtils.error(40000, "关卡ID不能为空");
        }

        Level level = levelService.getById(id);
        if (level == null) {
            return ResultUtils.error(40400, "关卡不存在");
        }

        level.setPriority(LevelPriorityEnum.NORMAL.getValue());
        boolean result = levelService.updateById(level);
        return ResultUtils.success(result);
    }

    @PostMapping("/level/setPriority")
    @Operation(summary = "批量设置关卡优先级")
    public BaseResponse<Boolean> setLevelPriority(@RequestParam String ids,
                                                  @RequestParam Integer priority,
                                                  HttpServletRequest request) {
        userService.checkAdminAuth(request);

        if (StrUtil.isBlank(ids) || priority == null) {
            return ResultUtils.error(40000, "参数不能为空");
        }

        if (LevelPriorityEnum.getEnumByValue(priority) == null) {
            return ResultUtils.error(40000, "无效的优先级值");
        }

        String[] idArray = ids.split(",");
        for (String id : idArray) {
            if (StrUtil.isNotBlank(id.trim())) {
                Level level = levelService.getById(id.trim());
                if (level != null) {
                    level.setPriority(priority);
                    levelService.updateById(level);
                }
            }
        }

        return ResultUtils.success(true);
    }
}
