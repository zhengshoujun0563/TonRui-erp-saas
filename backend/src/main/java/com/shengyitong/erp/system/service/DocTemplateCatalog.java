package com.shengyitong.erp.system.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 全系统单据与基本档案模板元数据目录（完全对齐畅捷通·好生意单据模板设置体系）。
 * 所有业务模块表单（采购/销售/库存/资金/基本档案）共享此元数据契约。
 */
public final class DocTemplateCatalog {

    private DocTemplateCatalog() {}

    public record TplFieldDef(
            String sec,
            String key,
            String label,
            String dataType,
            String enumCode,
            String refSource,
            String helpTip,
            boolean core,
            boolean sysRo,
            boolean visible,
            boolean req,
            Integer width,
            Integer colSpan,
            boolean sum
    ) {}

    public record RefAttrDef(String attrKey, String attrLabel, String dataType) {}

    public record DocItem(String code, String label, String bodyTabLabel, boolean hasBody) {}

    public record DocGroup(String groupCode, String groupName, List<DocItem> items) {}

    /** 左侧折叠树：5 大业务分组 22 种单据与基本档案 */
    public static List<DocGroup> tree() {
        return List.of(
                new DocGroup("PURCHASE", "采购管理", List.of(
                        new DocItem("PR", "采购申请单", "表体区-采购申请单明细", true),
                        new DocItem("PO", "采购订单", "表体区-采购订单明细", true),
                        new DocItem("PUR_RECEIPT", "进货单", "表体区-进货单明细", true),
                        new DocItem("PUR_FEE_APPORTION", "采购费用分摊单", "表体区-采购费用分摊明细", true)
                )),
                new DocGroup("SALES", "销售管理", List.of(
                        new DocItem("SAL_QUOTE", "销售报价单", "表体区-销售报价单明细", true),
                        new DocItem("SO", "销售订单", "表体区-销售订单明细", true),
                        new DocItem("SAL_DELIVERY", "销货单", "表体区-销货单明细", true),
                        new DocItem("SAL_RETURN", "销售退货单", "表体区-销售退货单明细", true)
                )),
                new DocGroup("INVENTORY", "库存核算", List.of(
                        new DocItem("INV_OTHER_IN", "其他入库单", "表体区-其他入库单明细", true),
                        new DocItem("INV_OTHER_OUT", "其他出库单", "表体区-其他出库单明细", true),
                        new DocItem("INV_TRANSFER", "调拨单", "表体区-调拨单明细", true),
                        new DocItem("INV_STOCKTAKE", "盘点单", "表体区-盘点单明细", true),
                        new DocItem("INV_COST_ADJ", "成本调整单", "表体区-成本调整单明细", true),
                        new DocItem("INV_TRANSFORM", "形态转换单", "表体区-形态转换单明细", true)
                )),
                new DocGroup("FINANCE", "资金往来", List.of(
                        new DocItem("FIN_RECEIPT", "收款单", "表体区-收款单明细", true),
                        new DocItem("FIN_PAYMENT", "付款单", "表体区-付款单明细", true),
                        new DocItem("FIN_INCOME", "收入单", "表体区-收入单明细", true),
                        new DocItem("FIN_EXPENSE", "费用单", "表体区-费用单明细", true),
                        new DocItem("FIN_TRANSFER", "资金转账单", "表体区-资金转账明细", true)
                )),
                new DocGroup("MASTER", "基本档案", List.of(
                        new DocItem("MST_CUSTOMER", "客户", "扩展联系人明细", false),
                        new DocItem("MST_SUPPLIER", "供应商", "扩展联系人明细", false),
                        new DocItem("MST_SKU", "商品", "辅助单位/价格明细", false),
                        new DocItem("MST_WAREHOUSE", "仓库", "库位明细", false)
                ))
        );
    }

    public static List<String> allDocTypes() {
        List<String> list = new ArrayList<>();
        for (DocGroup g : tree()) {
            for (DocItem item : g.items()) {
                list.add(item.code());
            }
        }
        return list;
    }

    /** 点击列名旁 (+) 按钮可带出的关联引用只读属性字典 */
    public static Map<String, List<RefAttrDef>> refAttributeCatalog() {
        Map<String, List<RefAttrDef>> m = new LinkedHashMap<>();
        m.put("DEPT", List.of(
                new RefAttrDef("deptCode", "部门编码", "TEXT")
        ));
        m.put("EMP", List.of(
                new RefAttrDef("empCode", "员工编码", "TEXT"),
                new RefAttrDef("position", "职位", "TEXT"),
                new RefAttrDef("mobile", "联系电话", "TEXT")
        ));
        m.put("PROJECT", List.of(
                new RefAttrDef("projectCode", "项目编码", "TEXT"),
                new RefAttrDef("categoryName", "项目分类", "TEXT")
        ));
        m.put("PARTNER", List.of(
                new RefAttrDef("partnerCode", "往来单位编码", "TEXT"),
                new RefAttrDef("categoryName", "往来单位分类", "TEXT"),
                new RefAttrDef("contactName", "联系人", "TEXT"),
                new RefAttrDef("contactMobile", "联系电话", "TEXT"),
                new RefAttrDef("address", "联系地址", "TEXT"),
                new RefAttrDef("priceLevelEnum", "价格等级", "TEXT")
        ));
        m.put("WAREHOUSE", List.of(
                new RefAttrDef("warehouseCode", "仓库编码", "TEXT"),
                new RefAttrDef("categoryName", "仓库分类", "TEXT"),
                new RefAttrDef("address", "仓库地址", "TEXT")
        ));
        m.put("SKU", List.of(
                new RefAttrDef("barcode", "商品条码", "TEXT"),
                new RefAttrDef("skuCode", "商品编码", "TEXT"),
                new RefAttrDef("spec", "规格型号", "TEXT"),
                new RefAttrDef("aliasName", "商品别名", "TEXT"),
                new RefAttrDef("categoryName", "商品分类", "TEXT"),
                new RefAttrDef("refPurchasePrice", "参考进价", "DECIMAL"),
                new RefAttrDef("refSalePrice", "参考售价", "DECIMAL")
        ));
        m.put("ACCOUNT", List.of(
                new RefAttrDef("accountCode", "账号编码", "TEXT"),
                new RefAttrDef("bankName", "开户银行", "TEXT"),
                new RefAttrDef("bankAccountNo", "银行账号", "TEXT")
        ));
        return m;
    }

    public static String defaultMemoryConfigJson() {
        return """
                {"rememberWarehouse":true,"rememberHandler":true,"rememberDept":false,"rememberAccount":true,"rememberSettlement":true,"rememberTaxRate":false,"showFooterSummary":true,"showQtySum":true,"showAmountSum":true,"showTaxAmountSum":true}""";
    }

    public static String defaultLayoutConfigJson() {
        return """
                {"headerCols":4,"footerCols":4,"tableDensity":"normal"}""";
    }

    private static TplFieldDef h(String key, String label, String type, String enumCode, String ref,
                                 String tip, boolean core, boolean sysRo, boolean vis, boolean req) {
        return new TplFieldDef("HEADER", key, label, type, enumCode, ref, tip, core, sysRo, vis, req, null, 1, false);
    }

    private static TplFieldDef b(String key, String label, String type, String enumCode, String ref,
                                 String tip, boolean core, boolean sysRo, boolean vis, boolean req, int width, boolean sum) {
        return new TplFieldDef("BODY", key, label, type, enumCode, ref, tip, core, sysRo, vis, req, width, 1, sum);
    }

    private static TplFieldDef f(String key, String label, String type, boolean sysRo, boolean vis) {
        return new TplFieldDef("FOOTER", key, label, type, null, null, null, false, sysRo, vis, false, null, 1, false);
    }

    private static List<TplFieldDef> standardFooter() {
        return List.of(
                f("remark", "备注", "TEXT", false, true),
                f("createdByName", "制单人", "TEXT", true, true),
                f("createdAt", "制单时间", "TEXT", true, true),
                f("approvedByName", "审核人", "TEXT", true, true),
                f("approvedAt", "审核时间", "TEXT", true, true),
                f("updatedByName", "最后修改人", "TEXT", true, false),
                f("printCount", "打印次数", "DECIMAL", true, false)
        );
    }

    public static List<TplFieldDef> defaultFieldsFor(String docType) {
        List<TplFieldDef> list = new ArrayList<>();
        switch (docType) {
            case "PR" -> {
                // 1:1 复刻好生意采购申请单表头全部 15+ 字段（含 + 关联属性与 ? 说明）
                list.add(h("docNo", "单据编号", "TEXT", null, null, null, true, true, true, true));
                list.add(h("bizDate", "单据日期", "DATE", null, null, null, true, false, true, true));
                list.add(h("receiptStatus", "进货状态", "TEXT", null, null, "由下游进货单自动回写", false, true, false, false));
                list.add(h("deptId", "申请部门", "REF", null, "DEPT", null, false, false, true, false));
                list.add(h("applicantId", "申请人", "REF", null, "EMP", null, false, false, true, true));
                list.add(h("projectId", "项目", "REF", null, "PROJECT", null, false, false, false, false));
                list.add(h("suggestSupplierId", "建议供应商", "REF", null, "PARTNER", null, false, false, false, false));
                list.add(h("requireDate", "需求日期", "DATE", null, null, null, false, false, true, false));
                list.add(h("receiveAddress", "收货地址", "TEXT", null, null, null, false, false, true, false));
                list.add(h("warehouseId", "要货仓库", "REF", null, "WAREHOUSE", null, false, false, false, false));
                list.add(h("outWarehouseId", "出库仓库", "REF", null, "WAREHOUSE", null, false, false, false, false));
                list.add(h("salesOrderNo", "销售订单", "TEXT", null, null, null, false, false, false, false));
                list.add(h("sourceDocType", "来源单据", "TEXT", null, null, "生单自动带出，不可手工修改", false, true, false, false));
                list.add(h("sourceDocNo", "来源单号", "TEXT", null, null, "生单自动带出，不可手工修改", false, true, false, false));
                list.add(h("packageCount", "件数", "DECIMAL", null, null, "根据表体明细商品件数自动汇总", false, true, false, false));
                list.add(h("attachmentFlow", "附件流转", "BOOLEAN", null, null, null, false, false, false, false));
                list.add(h("attachmentCount", "附件数", "DECIMAL", null, null, "单据上传附件张数统计", false, true, false, false));
                // 表体
                list.add(b("skuId", "商品", "REF", null, "SKU", null, true, false, true, true, 220, false));
                list.add(b("skuCode", "商品编码", "TEXT", null, null, null, false, true, true, false, 120, false));
                list.add(b("barcode", "条形码", "TEXT", null, null, null, false, true, false, false, 130, false));
                list.add(b("spec", "规格型号", "TEXT", null, null, null, false, true, true, false, 120, false));
                list.add(b("unitName", "计量单位", "TEXT", null, null, null, false, true, true, false, 88, false));
                list.add(b("availableQty", "可用量", "DECIMAL", null, null, null, false, true, true, false, 100, false));
                list.add(b("qty", "请购数量", "DECIMAL", null, null, null, true, false, true, true, 115, true));
                list.add(b("refPrice", "参考进价", "DECIMAL", null, null, null, false, false, true, false, 110, false));
                list.add(b("amount", "参考金额", "DECIMAL", null, null, null, false, true, true, false, 120, true));
                list.add(b("requireDate", "明细需求日期", "DATE", null, null, null, false, false, false, false, 125, false));
                list.add(b("remark", "行备注", "TEXT", null, null, null, false, false, true, false, 160, false));
                list.addAll(standardFooter());
            }
            case "PO", "PUR_RECEIPT" -> {
                list.add(h("docNo", "单据编号", "TEXT", null, null, null, true, true, true, true));
                list.add(h("bizDate", "单据日期", "DATE", null, null, null, true, false, true, true));
                list.add(h("supplierId", "供应商", "REF", null, "PARTNER", null, true, false, true, true));
                list.add(h("warehouseId", "入库仓库", "REF", null, "WAREHOUSE", null, true, false, true, true));
                list.add(h("deptId", "部门", "REF", null, "DEPT", null, false, false, true, false));
                list.add(h("purchaserId", "采购员", "REF", null, "EMP", null, false, false, true, false));
                list.add(h("projectId", "项目", "REF", null, "PROJECT", null, false, false, false, false));
                list.add(h("invoiceType", "票据类型", "ENUM", "INVOICE_TYPE", null, null, false, false, true, false));
                list.add(h("paymentTerm", "付款条件", "ENUM", "PAYMENT_TERM", null, null, false, false, false, false));
                list.add(h("deliveryDate", "预计到货日期", "DATE", null, null, null, false, false, true, false));
                list.add(h("sourceDocNo", "来源单号", "TEXT", null, null, null, false, true, false, false));
                list.add(h("remark", "单据备注", "TEXT", null, null, null, false, false, true, false));
                // 表体
                list.add(b("skuId", "商品", "REF", null, "SKU", null, true, false, true, true, 220, false));
                list.add(b("skuCode", "商品编码", "TEXT", null, null, null, false, true, true, false, 115, false));
                list.add(b("spec", "规格型号", "TEXT", null, null, null, false, true, true, false, 120, false));
                list.add(b("unitName", "计量单位", "TEXT", null, null, null, false, true, true, false, 88, false));
                list.add(b("qty", "数量", "DECIMAL", null, null, null, true, false, true, true, 110, true));
                list.add(b("unitPrice", "单价", "DECIMAL", null, null, null, false, false, true, false, 110, false));
                list.add(b("taxRate", "税率%", "DECIMAL", null, null, null, false, false, true, false, 90, false));
                list.add(b("taxUnitPrice", "含税单价", "DECIMAL", null, null, null, true, false, true, true, 120, false));
                list.add(b("discountRate", "折扣%", "DECIMAL", null, null, null, false, false, false, false, 90, false));
                list.add(b("taxAmount", "税额", "DECIMAL", null, null, null, false, true, true, false, 115, true));
                list.add(b("amount", "含税金额", "DECIMAL", null, null, null, true, true, true, false, 130, true));
                list.add(b("isGift", "赠品", "BOOLEAN", null, null, null, false, false, true, false, 70, false));
                list.add(b("remark", "行备注", "TEXT", null, null, null, false, false, true, false, 150, false));
                list.addAll(standardFooter());
            }
            case "PUR_FEE_APPORTION" -> {
                list.add(h("docNo", "单据编号", "TEXT", null, null, null, true, true, true, true));
                list.add(h("bizDate", "单据日期", "DATE", null, null, null, true, false, true, true));
                list.add(h("apportionMethod", "分摊方式", "TEXT", null, null, "按金额/按数量/按重量分摊到进货商品成本", true, false, true, true));
                list.add(h("handlerId", "经手人", "REF", null, "EMP", null, false, false, true, false));
                list.add(h("remark", "备注", "TEXT", null, null, null, false, false, true, false));
                list.add(b("sourceDocNo", "进货单号", "TEXT", null, null, null, true, true, true, true, 160, false));
                list.add(b("skuId", "商品", "REF", null, "SKU", null, true, true, true, true, 200, false));
                list.add(b("qty", "进货数量", "DECIMAL", null, null, null, false, true, true, false, 110, true));
                list.add(b("origAmount", "原进货金额", "DECIMAL", null, null, null, false, true, true, false, 125, true));
                list.add(b("apportionFee", "分摊费用金额", "DECIMAL", null, null, null, true, false, true, true, 130, true));
                list.add(b("remark", "行备注", "TEXT", null, null, null, false, false, true, false, 150, false));
                list.addAll(standardFooter());
            }
            case "SAL_QUOTE", "SO", "SAL_DELIVERY", "SAL_RETURN" -> {
                list.add(h("docNo", "单据编号", "TEXT", null, null, null, true, true, true, true));
                list.add(h("bizDate", "单据日期", "DATE", null, null, null, true, false, true, true));
                list.add(h("customerId", "客户", "REF", null, "PARTNER", null, true, false, true, true));
                list.add(h("warehouseId", "出库仓库", "REF", null, "WAREHOUSE", null, true, false, true, true));
                list.add(h("deptId", "部门", "REF", null, "DEPT", null, false, false, true, false));
                list.add(h("salesmanId", "业务员", "REF", null, "EMP", null, false, false, true, false));
                list.add(h("projectId", "项目", "REF", null, "PROJECT", null, false, false, false, false));
                list.add(h("deliveryMethod", "送货方式", "ENUM", "DELIVERY_METHOD", null, null, false, false, true, false));
                list.add(h("deliveryAddr", "收货地址", "TEXT", null, null, null, false, false, true, false));
                list.add(h("contactName", "联系人", "TEXT", null, null, null, false, false, true, false));
                list.add(h("contactMobile", "联系电话", "TEXT", null, null, null, false, false, true, false));
                list.add(h("invoiceType", "票据类型", "ENUM", "INVOICE_TYPE", null, null, false, false, false, false));
                list.add(h("remark", "单据备注", "TEXT", null, null, null, false, false, true, false));
                // 表体
                list.add(b("skuId", "商品", "REF", null, "SKU", null, true, false, true, true, 220, false));
                list.add(b("skuCode", "商品编码", "TEXT", null, null, null, false, true, true, false, 115, false));
                list.add(b("spec", "规格型号", "TEXT", null, null, null, false, true, true, false, 120, false));
                list.add(b("unitName", "计量单位", "TEXT", null, null, null, false, true, true, false, 88, false));
                list.add(b("stockQty", "可用库存", "DECIMAL", null, null, null, false, true, true, false, 100, false));
                list.add(b("qty", "数量", "DECIMAL", null, null, null, true, false, true, true, 110, true));
                list.add(b("unitPrice", "单价", "DECIMAL", null, null, null, true, false, true, true, 115, false));
                list.add(b("discountRate", "折扣%", "DECIMAL", null, null, null, false, false, true, false, 90, false));
                list.add(b("taxRate", "税率%", "DECIMAL", null, null, null, false, false, false, false, 90, false));
                list.add(b("amount", "金额", "DECIMAL", null, null, null, true, true, true, false, 130, true));
                list.add(b("isGift", "赠品", "BOOLEAN", null, null, null, false, false, true, false, 70, false));
                list.add(b("remark", "行备注", "TEXT", null, null, null, false, false, true, false, 150, false));
                list.addAll(standardFooter());
            }
            case "INV_OTHER_IN", "INV_OTHER_OUT" -> {
                boolean isIn = "INV_OTHER_IN".equals(docType);
                list.add(h("docNo", "单据编号", "TEXT", null, null, null, true, true, true, true));
                list.add(h("bizDate", "业务日期", "DATE", null, null, null, true, false, true, true));
                list.add(h("warehouseId", isIn ? "入库仓库" : "出库仓库", "REF", null, "WAREHOUSE", null, true, false, true, true));
                list.add(h("reasonEnumCode", isIn ? "入库原因" : "出库原因", "ENUM", isIn ? "OTHER_IN_REASON" : "OTHER_OUT_REASON", null, null, false, false, true, false));
                list.add(h("deptId", "业务部门", "REF", null, "DEPT", null, false, false, false, false));
                list.add(h("handlerId", "经手人", "REF", null, "EMP", null, false, false, false, false));
                list.add(h("projectId", "项目", "REF", null, "PROJECT", null, false, false, false, false));
                list.add(h("remark", "单据备注", "TEXT", null, null, null, false, false, true, false));
                // 表体
                list.add(b("skuId", "商品", "REF", null, "SKU", null, true, false, true, true, 240, false));
                list.add(b("skuCode", "商品编码", "TEXT", null, null, null, false, true, false, false, 120, false));
                list.add(b("spec", "规格型号", "TEXT", null, null, null, false, true, false, false, 120, false));
                list.add(b("unitName", "计量单位", "TEXT", null, null, null, false, true, false, false, 88, false));
                list.add(b("qty", isIn ? "入库数量" : "出库数量", "DECIMAL", null, null, null, true, false, true, true, 130, true));
                list.add(b("unitCost", "单位成本", "DECIMAL", null, null, null, true, false, true, true, 140, false));
                list.add(b("amount", "行金额", "DECIMAL", null, null, "数量 × 单位成本自动计算", true, true, true, false, 140, true));
                list.add(b("remark", "行备注", "TEXT", null, null, null, false, false, true, false, 160, false));
                list.addAll(standardFooter());
            }
            case "INV_TRANSFER" -> {
                list.add(h("docNo", "单据编号", "TEXT", null, null, null, true, true, true, true));
                list.add(h("bizDate", "调拨日期", "DATE", null, null, null, true, false, true, true));
                list.add(h("outWarehouseId", "调出仓库", "REF", null, "WAREHOUSE", null, true, false, true, true));
                list.add(h("inWarehouseId", "调入仓库", "REF", null, "WAREHOUSE", null, true, false, true, true));
                list.add(h("handlerId", "经手人", "REF", null, "EMP", null, false, false, true, false));
                list.add(h("remark", "单据备注", "TEXT", null, null, null, false, false, true, false));
                list.add(b("skuId", "商品", "REF", null, "SKU", null, true, false, true, true, 230, false));
                list.add(b("spec", "规格型号", "TEXT", null, null, null, false, true, true, false, 120, false));
                list.add(b("unitName", "计量单位", "TEXT", null, null, null, false, true, true, false, 88, false));
                list.add(b("qty", "调拨数量", "DECIMAL", null, null, null, true, false, true, true, 120, true));
                list.add(b("unitCost", "调拨成本单价", "DECIMAL", null, null, null, false, true, true, false, 130, false));
                list.add(b("amount", "调拨成本金额", "DECIMAL", null, null, null, false, true, true, false, 130, true));
                list.add(b("remark", "行备注", "TEXT", null, null, null, false, false, true, false, 150, false));
                list.addAll(standardFooter());
            }
            case "INV_STOCKTAKE", "INV_COST_ADJ", "INV_TRANSFORM" -> {
                list.add(h("docNo", "单据编号", "TEXT", null, null, null, true, true, true, true));
                list.add(h("bizDate", "业务日期", "DATE", null, null, null, true, false, true, true));
                list.add(h("warehouseId", "仓库", "REF", null, "WAREHOUSE", null, true, false, true, true));
                list.add(h("handlerId", "经手人", "REF", null, "EMP", null, false, false, true, false));
                list.add(h("remark", "备注", "TEXT", null, null, null, false, false, true, false));
                list.add(b("skuId", "商品", "REF", null, "SKU", null, true, false, true, true, 230, false));
                list.add(b("spec", "规格型号", "TEXT", null, null, null, false, true, true, false, 120, false));
                list.add(b("unitName", "计量单位", "TEXT", null, null, null, false, true, true, false, 88, false));
                list.add(b("qty", "数量", "DECIMAL", null, null, null, true, false, true, true, 120, true));
                list.add(b("amount", "金额", "DECIMAL", null, null, null, false, false, true, false, 130, true));
                list.add(b("remark", "行备注", "TEXT", null, null, null, false, false, true, false, 160, false));
                list.addAll(standardFooter());
            }
            case "FIN_RECEIPT", "FIN_PAYMENT", "FIN_INCOME", "FIN_EXPENSE", "FIN_TRANSFER" -> {
                list.add(h("docNo", "单据编号", "TEXT", null, null, null, true, true, true, true));
                list.add(h("bizDate", "单据日期", "DATE", null, null, null, true, false, true, true));
                list.add(h("partnerId", "往来单位", "REF", null, "PARTNER", null, !"FIN_TRANSFER".equals(docType), false, !"FIN_TRANSFER".equals(docType), !"FIN_TRANSFER".equals(docType)));
                list.add(h("deptId", "部门", "REF", null, "DEPT", null, false, false, true, false));
                list.add(h("handlerId", "经手人", "REF", null, "EMP", null, false, false, true, false));
                list.add(h("projectId", "项目", "REF", null, "PROJECT", null, false, false, false, false));
                list.add(h("remark", "单据备注", "TEXT", null, null, null, false, false, true, false));
                list.add(b("accountId", "结算账号", "REF", null, "ACCOUNT", null, true, false, true, true, 200, false));
                list.add(b("settlementMethod", "结算方式", "REF", null, null, null, true, false, true, true, 130, false));
                list.add(b("amount", "金额", "DECIMAL", null, null, null, true, false, true, true, 140, true));
                list.add(b("remark", "行备注", "TEXT", null, null, null, false, false, true, false, 180, false));
                list.addAll(standardFooter());
            }
            case "MST_CUSTOMER", "MST_SUPPLIER" -> {
                boolean isCust = "MST_CUSTOMER".equals(docType);
                list.add(h("partnerCode", isCust ? "客户编码" : "供应商编码", "TEXT", null, null, null, true, false, true, false));
                list.add(h("partnerName", isCust ? "客户名称" : "供应商名称", "TEXT", null, null, null, true, false, true, true));
                list.add(h("categoryName", isCust ? "客户分类" : "供应商分类", "TEXT", null, null, null, false, false, true, false));
                list.add(h("deptId", "分管部门", "REF", null, "DEPT", null, false, false, true, false));
                list.add(h("salesmanId", "分管人员", "REF", null, "EMP", null, false, false, true, false));
                if (isCust) {
                    list.add(h("priceLevelEnum", "客户价格等级", "ENUM", "PRICE_LEVEL", null, null, false, false, true, false));
                }
                list.add(h("discountRate", "商品折扣%", "DECIMAL", null, null, null, false, false, true, false));
                list.add(h("paymentTermEnum", "收付款条件", "ENUM", "PAYMENT_TERM", null, null, false, false, true, false));
                list.add(h("defaultWarehouseId", "默认仓库", "REF", null, "WAREHOUSE", null, false, false, isCust, false));
                list.add(h("contactName", "主联系人", "TEXT", null, null, null, false, false, true, false));
                list.add(h("contactMobile", "联系电话", "TEXT", null, null, null, false, false, true, false));
                list.add(h("creditLimit", "信用额度", "DECIMAL", null, null, null, false, false, isCust, false));
                list.add(h("address", "联系地址", "TEXT", null, null, null, false, false, true, false));
                list.add(h("remark", "备注", "TEXT", null, null, null, false, false, true, false));
                list.add(f("createdAt", "建档时间", "TEXT", true, true));
                list.add(f("updatedAt", "最后修改时间", "TEXT", true, true));
            }
            case "MST_SKU" -> {
                list.add(h("skuCode", "商品编码", "TEXT", null, null, null, true, false, true, false));
                list.add(h("skuName", "商品名称", "TEXT", null, null, null, true, false, true, true));
                list.add(h("barcode", "商品条码", "TEXT", null, null, null, false, false, true, false));
                list.add(h("spec", "规格型号", "TEXT", null, null, null, false, false, true, false));
                list.add(h("aliasName", "商品别名", "TEXT", null, null, null, false, false, true, false));
                list.add(h("skuType", "商品类型", "TEXT", null, null, null, false, false, true, false));
                list.add(h("costingMethod", "计价方式", "TEXT", null, null, null, false, false, true, false));
                list.add(h("baseUnitId", "主计量单位", "REF", null, null, null, true, false, true, true));
                list.add(h("auxUnitName", "辅助计量单位1", "TEXT", null, null, null, false, false, true, false));
                list.add(h("saleUnitName", "销售单位", "TEXT", null, null, null, false, false, true, false));
                list.add(h("refPurchasePrice", "参考进价", "DECIMAL", null, null, null, false, false, true, false));
                list.add(h("refSalePrice", "参考售价", "DECIMAL", null, null, null, false, false, true, false));
                list.add(h("memberPrice", "会员价", "DECIMAL", null, null, null, false, false, true, false));
                list.add(h("refCost", "参考成本", "DECIMAL", null, null, null, false, false, true, false));
                list.add(f("createdAt", "建档时间", "TEXT", true, true));
            }
            default -> { // MST_WAREHOUSE 等
                list.add(h("warehouseCode", "仓库编码", "TEXT", null, null, null, true, false, true, false));
                list.add(h("warehouseName", "仓库名称", "TEXT", null, null, null, true, false, true, true));
                list.add(h("categoryName", "仓库分类", "TEXT", null, null, null, false, false, true, false));
                list.add(h("address", "仓库地址", "TEXT", null, null, null, false, false, true, false));
                list.add(h("plateNo", "车牌号码", "TEXT", null, null, null, false, false, true, false));
                list.add(h("loadWeight", "载重量(吨)", "DECIMAL", null, null, null, false, false, true, false));
                list.add(h("vehicleRemark", "车仓说明", "TEXT", null, null, null, false, false, true, false));
                list.add(h("remark", "仓库备注", "TEXT", null, null, null, false, false, true, false));
                list.add(f("createdAt", "建立日期", "TEXT", true, true));
            }
        }
        return list;
    }
}
