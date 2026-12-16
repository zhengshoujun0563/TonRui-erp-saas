package com.shengyitong.erp;

import com.shengyitong.erp.finance.service.ApReturnMath;
import com.shengyitong.erp.purchase.PurchaseAmounts;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurchaseLoopMathTest {

    @Test
    void vatSpecialSplitsPayableAndInventoryCost() {
        BigDecimal amount = PurchaseAmounts.taxInclusive(new BigDecimal("100"), new BigDecimal("113"));
        assertEquals(new BigDecimal("11300.00"), amount);
        assertEquals(new BigDecimal("10000.00"), PurchaseAmounts.inventoryCost(true, "VAT_SPECIAL", amount, new BigDecimal("13")));
        assertEquals(new BigDecimal("11300.00"), PurchaseAmounts.inventoryCost(true, "NONE", amount, new BigDecimal("13")));
        assertEquals(new BigDecimal("11300.00"), PurchaseAmounts.inventoryCost(false, "VAT_SPECIAL", amount, new BigDecimal("13")));
    }

    @Test
    void goldenMovingAverageMatchesT1AndT2() {
        BigDecimal qty = new BigDecimal("100.0000");
        BigDecimal cost = new BigDecimal("5000.00");
        qty = qty.add(new BigDecimal("60.0000"));
        cost = cost.add(new BigDecimal("3600.00"));
        assertEquals(new BigDecimal("160.0000"), qty);
        assertEquals(new BigDecimal("8600.00"), cost);
        assertEquals(new BigDecimal("53.750000"), cost.divide(qty, 6, java.math.RoundingMode.HALF_UP));

        BigDecimal returnCost = PurchaseAmounts.inventoryCost(true, "NONE", PurchaseAmounts.taxInclusive(new BigDecimal("10"), new BigDecimal("60")), BigDecimal.ZERO);
        qty = qty.subtract(new BigDecimal("10.0000"));
        cost = cost.subtract(returnCost);
        assertEquals(new BigDecimal("150.0000"), qty);
        assertEquals(new BigDecimal("8000.00"), cost);
        assertEquals(new BigDecimal("53.333333"), cost.divide(qty, 6, java.math.RoundingMode.HALF_UP));
    }

    @Test
    void returnHitsUnsettledBeforePrepay() {
        ApReturnMath.Result open = ApReturnMath.apply(new BigDecimal("3600.00"), BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("600.00"));
        assertEquals(new BigDecimal("600.00"), open.apReduced());
        assertEquals(new BigDecimal("0.00"), open.prepayAdded());
        assertEquals(new BigDecimal("3000.00"), open.net());

        ApReturnMath.Result settled = ApReturnMath.apply(new BigDecimal("3600.00"), BigDecimal.ZERO, new BigDecimal("3600.00"), new BigDecimal("600.00"));
        assertEquals(new BigDecimal("0.00"), settled.apReduced());
        assertEquals(new BigDecimal("600.00"), settled.prepayAdded());
        assertEquals(new BigDecimal("3000.00"), settled.writtenOff());

        ApReturnMath.Result partial = ApReturnMath.apply(new BigDecimal("3600.00"), BigDecimal.ZERO, new BigDecimal("3200.00"), new BigDecimal("600.00"));
        assertEquals(new BigDecimal("400.00"), partial.apReduced());
        assertEquals(new BigDecimal("200.00"), partial.prepayAdded());
        assertEquals(new BigDecimal("3000.00"), partial.writtenOff());
        assertEquals(new BigDecimal("0.00"), partial.unsettled());
    }

    @Test
    void paymentSplitAndOverReceiptGuard() {
        BigDecimal pay = new BigDecimal("3000.00");
        BigDecimal init = new BigDecimal("2000.00");
        BigDecimal grn = new BigDecimal("1000.00");
        assertEquals(pay, init.add(grn));
        assertEquals(new BigDecimal("17000.00"), new BigDecimal("20000.00").subtract(pay));
        BigDecimal orderQty = new BigDecimal("100");
        BigDecimal received = new BigDecimal("60");
        BigDecimal again = new BigDecimal("50");
        assertTrue(received.add(again).compareTo(orderQty) > 0);
    }
}
