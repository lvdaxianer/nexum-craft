package com.nexumcraft.platform.model.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.model.service.ModelManagementService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台模型目录 REST 接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
@RestController
@Validated
@RequestMapping("/api/v1/models")
public class ModelController {
    private final ModelManagementService service;

    /**
     * 创建模型控制器。
     *
     * @param service 模型管理服务
     */
    public ModelController(ModelManagementService service) {
        this.service = service;
    }

    /**
     * 查询平台模型目录。
     *
     * @param query 筛选参数
     * @return 模型分页
     */
    @GetMapping
    public PageResponse<ModelResponse> list(@Valid @ModelAttribute ModelQuery query) {
        return service.list(query);
    }

    /**
     * 创建模型。
     *
     * @param actor 当前用户
     * @param request 创建请求
     * @return 新模型
     */
    @PostMapping
    public ResponseEntity<ModelResponse> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ModelRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(actor, request));
    }

    /**
     * 编辑模型。
     *
     * @param actor 当前用户
     * @param id 模型主键
     * @param request 编辑请求
     * @return 更新后的模型
     */
    @PutMapping("/{id}")
    public ModelResponse update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id,
            @Valid @RequestBody ModelRequest request) {
        return service.update(actor, id, request);
    }

    /**
     * 删除模型。
     *
     * @param actor 当前用户
     * @param id 模型主键
     * @return 空响应
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }

    /**
     * 设置默认模型。
     *
     * @param actor 当前用户
     * @param id 模型主键
     * @return 默认模型
     */
    @PostMapping("/{id}/default")
    public ModelResponse setDefault(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        return service.setDefault(actor, id);
    }

    /**
     * 切换模型启用状态。
     *
     * @param actor 当前用户
     * @param id 模型主键
     * @param request 启停请求
     * @return 更新后的模型
     */
    @PostMapping("/{id}/enabled")
    public ModelResponse setEnabled(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id,
            @Valid @RequestBody ModelEnabledRequest request) {
        return service.setEnabled(actor, id, request);
    }

    /**
     * 探测模型连接并返回服务端实测耗时。
     *
     * @param actor 当前用户
     * @param id 模型主键
     * @return 探测后的模型摘要
     */
    @PostMapping("/{id}/probe")
    public ModelResponse probe(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        return service.probe(actor, id);
    }
}
