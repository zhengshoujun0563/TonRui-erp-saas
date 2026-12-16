package com.shengyitong.erp.purchase;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 进货金额与入库存货成本口径。应付始终按含税金额；专票且开启税金处理时，库存成本取无税金额。
 */
public final class PurchaseAmounts {

    private PurchaseAmounts() {
    }

    public static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal qty(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(4, RoundingMode.HALF_UP);
    }

    public static BigDecimal price(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(6, RoundingMode.HALF_UP);
    }

    public static BigDecimal taxInclusive(BigDecimal qty, BigDecimal price) {
        return qty(qty).multiply(price(price)).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal exclusiveTax(BigDecimal taxInclusive, BigDecimal taxRatePercent) {
        BigDecimal rate = taxRatePercent == null ? BigDecimal.ZERO : taxRatePercent;
        BigDecimal divisor = BigDecimal.ONE.add(rate.movePointLeft(2));
        if (divisor.compareTo(BigDecimal.ZERO) == 0) {
            return money(taxInclusive);
        }
        return money(taxInclusive).divide(divisor, 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal inventoryCost(boolean handleTax, String invoiceType, BigDecimal taxInclusive, BigDecimal taxRatePercent) {
        if (handleTax && "VAT_SPECIAL".equalsIgnoreCase(invoiceType)) {
            return exclusiveTax(taxInclusive, taxRatePercent);
        }
        return money(taxInclusive);
    }

    public static BigDecimal costUnitPrice(BigDecimal costAmount, BigDecimal qty) {
        BigDecimal quantity = qty(qty);
        if (quantity.compareTo(BigDecimal.ZERO) == 0) {
            return price(BigDecimal.ZERO);
        }
        return money(costAmount).divide(quantity, 6, RoundingMode.HALF_UP);
    }
}
