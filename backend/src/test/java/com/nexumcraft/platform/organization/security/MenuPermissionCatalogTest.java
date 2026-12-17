package com.nexumcraft.platform.organization.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * 验证菜单权限目录只暴露叶子菜单权限。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
class MenuPermissionCatalogTest {
    /**
     * 验证菜单编码唯一且所有当前导航叶子节点都已登记。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldExposeUniqueLeafMenuPermissionsWithoutParentAuthorities() {
        var definitions = MenuPermissionCatalog.definitions();
        Set<String> codes = definitions.stream()
                .map(MenuPermissionDefinition::code)
                .collect(Collectors.toSet());

        assertThat(definitions).hasSize(14);
        assertThat(codes).hasSize(definitions.size());
        assertThat(codes).allMatch(code -> code.startsWith("menu:"));
        assertThat(definitions).allSatisfy(definition -> assertThat(codes)
                .doesNotContain("menu:" + definition.groupCode()));
        Set<String> routes = new HashSet<>(definitions.stream()
                .map(MenuPermissionDefinition::route)
                .toList());
        assertThat(routes).hasSize(definitions.size());
    }
}
