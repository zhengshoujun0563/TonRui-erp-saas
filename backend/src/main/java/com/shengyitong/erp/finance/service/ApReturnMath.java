package com.shengyitong.erp.finance.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 进货退货冲减应付：先冲未核销余额，超出部分转为预付，并保证已核销额不超过冲减后的净额。
 */
public final class ApReturnMath {

    public record Result(
            BigDecimal returnAdj,
            BigDecimal net,
            BigDecimal writtenOff,
            BigDecimal unsettled,
            BigDecimal apReduced,
            BigDecimal prepayAdded,
            BigDecimal writtenOffBefore
    ) {}

    private ApReturnMath() {
    }

    public static Result apply(BigDecimal original, BigDecimal returnAdj, BigDecimal writtenOff, BigDecimal returnAmount) {
        BigDecimal origin = money(original);
        BigDecimal adj = money(returnAdj).add(money(returnAmount));
        BigDecimal written = money(writtenOff);
        BigDecimal net = origin.subtract(adj).setScale(2, RoundingMode.HALF_UP);
        BigDecimal unsettledBefore = origin.subtract(money(returnAdj)).subtract(written).setScale(2, RoundingMode.HALF_UP);
        if (unsettledBefore.compareTo(BigDecimal.ZERO) < 0) {
            unsettledBefore = BigDecimal.ZERO.setScale(2);
        }
        BigDecimal apReduced = money(returnAmount).min(unsettledBefore);
        BigDecimal prepayAdded = money(returnAmount).subtract(apReduced).setScale(2, RoundingMode.HALF_UP);
        if (written.compareTo(net) > 0) {
            written = net.max(BigDecimal.ZERO.setScale(2));
        }
        BigDecimal unsettled = net.subtract(written).setScale(2, RoundingMode.HALF_UP);
        if (unsettled.compareTo(BigDecimal.ZERO) < 0) {
            unsettled = BigDecimal.ZERO.setScale(2);
        }
        return new Result(adj, net, written, unsettled, apReduced, prepayAdded, money(writtenOff));
    }

    private static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
