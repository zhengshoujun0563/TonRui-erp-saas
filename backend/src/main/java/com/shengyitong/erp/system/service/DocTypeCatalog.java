package com.shengyitong.erp.system.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统预置「单据类型」。编码与好生意现网单据类型一致，是各模块单据的稳定身份。
 * 用户可以改显示名或停用，不能改编码，也不能靠新增枚举值凭空多出一种单据。
 */
public final class DocTypeCatalog {

    public static final String TYPE_CODE = "DOC_TYPE";

    private DocTypeCatalog() {}

    /**
     * @param enumCode    好生意现网编码，账套内不可改
     * @param name        预置显示名
     * @param module      所属模块
     * @param direction   BLUE 正向，RED 退货或冲减，NONE 无红蓝
     * @param internalType 本系统编码规则、审核、模板使用的单据编码；没有对应模块时为空
     * @param postingGate true 表示新建和过账会检查该项是否停用
     * @param usage       这项编码实际挂住了什么
     */
    public record Entry(
            String enumCode,
            String name,
            String module,
            String direction,
            String internalType,
            boolean postingGate,
            String usage
    ) {}

    private static final List<Entry> ENTRIES = List.of(
            entry("GoodsReceipt-BLUE", "进货单", "采购", "BLUE", "PUR_RECEIPT", true,
                    "进货单。编码规则、审核、单据模板、入库和应付立账都认这个编码。停用后不能再新建或过账。"),
            entry("GoodsReceipt-RED", "采购退货单", "采购", "RED", "PUR_RETURN", true,
                    "进货退货。按退货成本出库，先冲未核销应付，超出转预付。停用后不能再新建或过账。"),
            entry("GoodsIssue-BLUE", "销货单", "销售", "BLUE", "SAL_DELIVERY", false,
                    "销货单名册。编码规则、审核和模板已挂此编码，销货单页面尚未开放。"),
            entry("GoodsIssue-RED", "销货退货单", "销售", "RED", "SAL_RETURN", false,
                    "销货退货名册。模板已挂此编码，单据页面尚未开放。"),
            entry("StockIn-BLUE", "其他入库单", "库存", "BLUE", "INV_OTHER_IN", true,
                    "其他入库。编码规则、审核、模板和库存入库认这个编码。停用后不能再新建或过账。"),
            entry("StockIn-RED", "其他入库退库单", "库存", "RED", null, false,
                    "好生意的红字其他入库。本版没有对应单据，停用只影响名册本身。"),
            entry("StockOut-BLUE", "其他出库单", "库存", "BLUE", "INV_OTHER_OUT", false,
                    "其他出库名册。编码规则、审核和模板已挂此编码，单据页面尚未开放。"),
            entry("StockOut-RED", "其他出库退库单", "库存", "RED", null, false,
                    "好生意的红字其他出库。本版没有对应单据。"),
            entry("StockTransfer-BLUE", "调拨单", "库存", "BLUE", "INV_TRANSFER", false,
                    "调拨单名册。编码规则、审核和模板已挂此编码，单据页面尚未开放。"),
            entry("SalesOrder-BLUE", "销售订单", "销售", "BLUE", "SO", false,
                    "销售订单名册。编码规则、审核和模板已挂此编码，单据页面尚未开放。"),
            entry("SalesOrder-RED", "销售订单退货", "销售", "RED", null, false,
                    "好生意的销售订单红单。本版没有对应单据。"),
            entry("PaymentAR-BLUE", "收款单", "资金", "BLUE", "FIN_RECEIPT", false,
                    "收款单名册。编码规则、审核和模板已挂此编码，单据页面尚未开放。"),
            entry("PaymentAR-RED", "红字收款单", "资金", "RED", null, false,
                    "好生意的红字收款。本版没有对应单据。"),
            entry("PaymentAP-BLUE", "付款单", "资金", "BLUE", "FIN_PAYMENT", true,
                    "付款单。核销应付，余额转预付，并写资金流水。停用后不能再新建或过账。"),
            entry("PaymentAP-RED", "红字付款单", "资金", "RED", null, false,
                    "好生意的红字付款。本版用反审核撤销付款，不另开红字付款单。"),
            entry("Revenue-BLUE", "其他收入单", "资金", "BLUE", "FIN_OTHER_INCOME", false,
                    "其他收入名册。审核设置已挂此编码，单据页面尚未开放。"),
            entry("Revenue-RED", "红字其他收入单", "资金", "RED", null, false,
                    "好生意的红字其他收入。本版没有对应单据。"),
            entry("Expense-BLUE", "费用单", "资金", "BLUE", "FIN_EXPENSE", false,
                    "费用单名册。审核设置已挂此编码，单据页面尚未开放。"),
            entry("Expense-RED", "红字费用单", "资金", "RED", null, false,
                    "好生意的红字费用单。本版没有对应单据。"),
            entry("StockBeginning-BLUE", "库存期初", "初始化", "BLUE", null, false,
                    "库存期初。走期初录入和账套启用，不走日常单据的新建过账开关。"),
            entry("StockCount-BLUE", "盘点单", "库存", "BLUE", "INV_STOCKTAKE", false,
                    "盘点单名册。编码规则、审核和模板已挂此编码，单据页面尚未开放。"),
            entry("FinTransfer-BLUE", "银行存取款单", "资金", "BLUE", "FIN_BANK_TRANSFER", false,
                    "银行存取款名册。审核设置已挂此编码，单据页面尚未开放。"),
            entry("ArBeginning-BLUE", "客户期初", "初始化", "BLUE", null, false,
                    "客户期初。走往来期初录入，不走日常单据的新建过账开关。"),
            entry("ApBeginning-BLUE", "供应商期初", "初始化", "BLUE", null, false,
                    "供应商期初。走往来期初录入，付款单可以核销这里产生的应付。"),
            entry("PurchaseOrder-BLUE", "采购订单", "采购", "BLUE", "PO", true,
                    "采购订单。过账只增加在途，不入库、不立应付。停用后不能再新建或过账。"),
            entry("PrePayARReverseAR-BLUE", "预收冲应收", "资金", "BLUE", "FIN_PRE_AR_OFFSET", false,
                    "预收冲应收名册。审核设置已挂此编码，单据页面尚未开放。"),
            entry("PrePayAPReverseAP-BLUE", "预付冲应付", "资金", "BLUE", "FIN_PRE_AP_OFFSET", true,
                    "预付冲应付。只冲预付和应付，不产生资金流水。停用后不能再新建或过账。"),
            entry("ArapApply", "核销单", "资金", "NONE", null, false,
                    "好生意把核销单列在单据类型里。本版的核销做在付款单上，没有独立核销单。"),
            entry("InventoryCostAdj-BLUE", "成本调整单", "库存", "BLUE", "INV_COST_ADJ", false,
                    "成本调整名册。编码规则、审核和模板已挂此编码，单据页面尚未开放。"),
            entry("PurchaseApply-BLUE", "采购申请单", "采购", "BLUE", "PR", false,
                    "采购申请名册。编码规则、审核和模板已挂此编码，单据页面尚未开放。")
    );

    private static final Map<String, Entry> BY_ENUM = indexEnum();
    private static final Map<String, Entry> BY_INTERNAL = indexInternal();

    public static List<Entry> entries() {
        return ENTRIES;
    }

    public static Entry byEnumCode(String enumCode) {
        if (enumCode == null) {
            return null;
        }
        return BY_ENUM.get(enumCode.trim());
    }

    public static Entry byInternal(String internalType) {
        if (internalType == null) {
            return null;
        }
        return BY_INTERNAL.get(internalType.trim());
    }

    private static Entry entry(String enumCode, String name, String module, String direction,
                               String internalType, boolean postingGate, String usage) {
        return new Entry(enumCode, name, module, direction, internalType, postingGate, usage);
    }

    private static Map<String, Entry> indexEnum() {
        Map<String, Entry> map = new LinkedHashMap<>();
        for (Entry entry : ENTRIES) {
            if (map.put(entry.enumCode(), entry) != null) {
                throw new IllegalStateException("单据类型编码重复: " + entry.enumCode());
            }
        }
        return Map.copyOf(map);
    }

    private static Map<String, Entry> indexInternal() {
        Map<String, Entry> map = new LinkedHashMap<>();
        for (Entry entry : ENTRIES) {
            if (entry.internalType() == null) {
                continue;
            }
            if (map.put(entry.internalType(), entry) != null) {
                throw new IllegalStateException("内部单据编码重复: " + entry.internalType());
            }
        }
        return Map.copyOf(map);
    }
}
