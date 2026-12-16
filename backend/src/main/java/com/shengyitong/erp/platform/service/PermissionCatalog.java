package com.shengyitong.erp.platform.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * S0+S1 全量权限码与预置角色矩阵（对齐 03-system-management.md §2.2(3) & 06-openapi-s0-s1.yaml）。
 */
public final class PermissionCatalog {

    private PermissionCatalog() {
    }

    /** 仅平台运营账号在登录时注入，禁止写入租户角色。 */
    public static final String PLATFORM_TENANT_MANAGE = "platform:tenant:manage";

    public static final Set<String> ALL_PERMS = Set.of(
            "system:option:view", "system:option:write",
            "system:audit_setting:view", "system:audit_setting:write",
            "system:role:view", "system:role:write",
            "system:security:view", "system:security:write",
            "system:template:view", "system:template:write",
            "system:code_rule:view", "system:code_rule:write",
            "system:enum:view", "system:enum:write",
            "system:init:view", "system:init:write", "system:init:enable",
            "system:audit_log:view",
            "doc:recycle:manage",
            "master:sku:view", "master:sku:write",
            "master:warehouse:view", "master:warehouse:write",
            "master:unit:view", "master:unit:write",
            "master:partner:view", "master:partner:write",
            "master:account:view", "master:account:write",
            "master:employee:view", "master:employee:write",
            "inv:other_in:view", "inv:other_in:write", "inv:other_in:post", "inv:other_in:unpost",
            "inv:stock:view",
            "pur:order:view", "pur:order:write", "pur:order:post", "pur:order:unpost",
            "pur:receipt:view", "pur:receipt:write", "pur:receipt:post", "pur:receipt:unpost",
            "pur:return:view", "pur:return:write", "pur:return:post", "pur:return:unpost",
            "fin:payment:view", "fin:payment:write", "fin:payment:post", "fin:payment:unpost",
            "pur:report:view"
    );

    public record PresetRoleDef(
            String roleCode,
            String roleName,
            boolean immutable,
            Set<String> perms,
            Map<String, Boolean> fieldPerms
    ) {}

    public static final List<PresetRoleDef> PRESET_ROLES = List.of(
            new PresetRoleDef(
                    "BOSS", "老板", true,
                    ALL_PERMS,
                    Map.of("PURCHASE_PRICE", true, "INVENTORY_COST", true, "GROSS_PROFIT", true, "CONTACT_MOBILE", true)
            ),
            new PresetRoleDef(
                    "PURCHASE", "采购", false,
                    Set.of("master:sku:view", "master:sku:write", "master:partner:view", "master:partner:write",
                            "master:warehouse:view", "master:unit:view", "inv:stock:view", "inv:other_in:view", "inv:other_in:write",
                            "pur:order:view", "pur:order:write", "pur:order:post",
                            "pur:receipt:view", "pur:receipt:write", "pur:receipt:post",
                            "pur:return:view", "pur:return:write", "pur:return:post",
                            "pur:report:view"),
                    Map.of("PURCHASE_PRICE", true, "INVENTORY_COST", false, "GROSS_PROFIT", false, "CONTACT_MOBILE", true)
            ),
            new PresetRoleDef(
                    "SALES", "销售", false,
                    Set.of("master:sku:view", "master:partner:view", "master:partner:write", "master:warehouse:view", "master:unit:view", "inv:stock:view"),
                    Map.of("PURCHASE_PRICE", false, "INVENTORY_COST", false, "GROSS_PROFIT", false, "CONTACT_MOBILE", true)
            ),
            new PresetRoleDef(
                    "WAREHOUSE", "库管", false,
                    Set.of("master:sku:view", "master:warehouse:view", "master:unit:view",
                            "inv:stock:view", "inv:other_in:view", "inv:other_in:write", "inv:other_in:post", "inv:other_in:unpost", "doc:recycle:manage",
                            "pur:receipt:view", "pur:receipt:post"),
                    Map.of("PURCHASE_PRICE", false, "INVENTORY_COST", false, "GROSS_PROFIT", false, "CONTACT_MOBILE", false)
            ),
            new PresetRoleDef(
                    "FINANCE", "财务", false,
                    Set.of("master:sku:view", "master:partner:view", "master:account:view", "master:account:write",
                            "inv:stock:view", "inv:other_in:view", "system:init:view", "system:init:write", "system:audit_log:view",
                            "pur:order:view", "pur:receipt:view", "pur:return:view", "pur:report:view",
                            "fin:payment:view", "fin:payment:write", "fin:payment:post", "fin:payment:unpost"),
                    Map.of("PURCHASE_PRICE", true, "INVENTORY_COST", true, "GROSS_PROFIT", true, "CONTACT_MOBILE", true)
            ),
            new PresetRoleDef(
                    "AUDITOR", "只读审计", false,
                    Set.of("master:sku:view", "master:partner:view", "master:warehouse:view", "master:account:view",
                            "inv:stock:view", "inv:other_in:view", "pur:order:view", "pur:receipt:view", "pur:return:view",
                            "pur:report:view", "fin:payment:view", "system:option:view", "system:audit_setting:view",
                            "system:role:view", "system:audit_log:view"),
                    Map.of("PURCHASE_PRICE", true, "INVENTORY_COST", true, "GROSS_PROFIT", true, "CONTACT_MOBILE", false)
            )
    );

    public static List<Map<String, String>> groupedCatalog() {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("system:option:view", "系统选项查看");
        labels.put("system:option:write", "系统选项修改");
        labels.put("system:audit_setting:view", "审核设置查看");
        labels.put("system:audit_setting:write", "审核设置修改");
        labels.put("system:role:view", "角色与权限查询");
        labels.put("system:role:write", "角色与成员授权管理");
        labels.put("system:security:view", "安全登录策略查看");
        labels.put("system:security:write", "安全登录策略修改与强踢");
        labels.put("system:template:view", "单据模板查看");
        labels.put("system:template:write", "单据模板修改");
        labels.put("system:code_rule:view", "编码规则查看");
        labels.put("system:code_rule:write", "编码规则修改");
        labels.put("system:enum:view", "枚举档案查看");
        labels.put("system:enum:write", "枚举档案维护");
        labels.put("system:init:view", "期初数据查看与试算");
        labels.put("system:init:write", "期初数据录入与导入");
        labels.put("system:init:enable", "账套正式启用");
        labels.put("system:audit_log:view", "系统操作日志查询");
        labels.put("doc:recycle:manage", "单据回收站管理");
        labels.put("master:sku:view", "商品档案查看");
        labels.put("master:sku:write", "商品档案增改停用");
        labels.put("master:warehouse:view", "仓库档案查看");
        labels.put("master:warehouse:write", "仓库档案维护");
        labels.put("master:unit:view", "计量单位查看");
        labels.put("master:unit:write", "计量单位维护");
        labels.put("master:partner:view", "客户供应商查看");
        labels.put("master:partner:write", "客户供应商维护");
        labels.put("master:account:view", "结算账户查看");
        labels.put("master:account:write", "结算账户维护");
        labels.put("master:employee:view", "部门员工查看");
        labels.put("master:employee:write", "部门员工与成员授权");
        labels.put("inv:stock:view", "实时库存结存查看");
        labels.put("inv:other_in:view", "其他入库单查看");
        labels.put("inv:other_in:write", "其他入库单编辑与提交");
        labels.put("inv:other_in:post", "其他入库单审核过账");
        labels.put("inv:other_in:unpost", "其他入库单反审核");
        labels.put("pur:order:view", "采购订单查看");
        labels.put("pur:order:write", "采购订单编辑");
        labels.put("pur:order:post", "采购订单审核过账");
        labels.put("pur:order:unpost", "采购订单反审核");
        labels.put("pur:receipt:view", "进货单查看");
        labels.put("pur:receipt:write", "进货单编辑");
        labels.put("pur:receipt:post", "进货单审核过账");
        labels.put("pur:receipt:unpost", "进货单反审核");
        labels.put("pur:return:view", "进货退货单查看");
        labels.put("pur:return:write", "进货退货单编辑");
        labels.put("pur:return:post", "进货退货单审核过账");
        labels.put("pur:return:unpost", "进货退货单反审核");
        labels.put("fin:payment:view", "付款单查看");
        labels.put("fin:payment:write", "付款单编辑");
        labels.put("fin:payment:post", "付款单审核过账");
        labels.put("fin:payment:unpost", "付款单反审核");
        labels.put("pur:report:view", "采购执行与供应商对账查看");
        return labels.entrySet().stream()
                .map(e -> Map.of("code", e.getKey(), "label", e.getValue()))
                .toList();
    }
}
