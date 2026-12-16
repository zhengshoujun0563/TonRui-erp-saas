package com.shengyitong.erp;

import com.shengyitong.erp.common.config.JacksonConfig;
import com.shengyitong.erp.inventory.entity.InvOtherIn;
import com.shengyitong.erp.inventory.entity.InvOtherInLine;
import com.shengyitong.erp.inventory.service.OtherStockInService;
import com.shengyitong.erp.inventory.service.StockLedgerService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MovingAverageCostUnitTest {

    @Test
    void movingAverageCostAndAbnormalDetectionFollowAdr004() {
        // 模拟 T0 期初 100 @ 50 = 5000，再入库 50 @ 60 = 3000 -> 150 @ 53.333333 = 8000
        BigDecimal qty = new BigDecimal("100.0000").add(new BigDecimal("50.0000"));
        BigDecimal totalCost = new BigDecimal("5000.00").add(new BigDecimal("3000.00"));
        BigDecimal avgCost = totalCost.divide(qty, 6, RoundingMode.HALF_UP);

        assertThat(qty).isEqualByComparingTo("150.0000");
        assertThat(totalCost).isEqualByComparingTo("8000.00");
        assertThat(avgCost).isEqualByComparingTo("53.333333");

        assertThat(StockLedgerService.isCostAbnormal(BigDecimal.ZERO, new BigDecimal("10.00"))).isTrue();
        assertThat(StockLedgerService.isCostAbnormal(new BigDecimal("5.0000"), new BigDecimal("-1.00"))).isTrue();
        assertThat(StockLedgerService.isCostAbnormal(BigDecimal.ZERO, BigDecimal.ZERO)).isFalse();
        assertThat(StockLedgerService.isCostAbnormal(qty, totalCost)).isFalse();
    }

    @Test
    void jacksonSerializesSnowflakeLongAndBigDecimalAsStringsAndRoundTripsDocDetail() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jsonMapperBuilderCustomizer().customize(builder);
        JsonMapper mapper = builder.build();

        String json = mapper.writeValueAsString(Map.of(
                "id", 1874512345678901248L,
                "amount", new BigDecimal("53.333333")
        ));

        assertThat(json).contains("\"1874512345678901248\"");
        assertThat(json).contains("\"53.333333\"");

        InvOtherIn h = new InvOtherIn();
        h.setId(1874512345678901248L);
        h.setBizDate(LocalDate.of(2026, 12, 15));
        h.setTotalQty(new BigDecimal("100.0000"));
        h.setTotalAmount(new BigDecimal("5000.00"));
        h.setStatus("POSTED");
        h.setPostedAt(LocalDateTime.of(2026, 12, 15, 10, 0));

        InvOtherInLine l = new InvOtherInLine();
        l.setId(1874512345678901249L);
        l.setQty(new BigDecimal("100.0000"));
        l.setUnitCost(new BigDecimal("50.000000"));
        l.setAmount(new BigDecimal("5000.00"));

        OtherStockInService.DocDetail detail = new OtherStockInService.DocDetail(h, List.of(l), false);
        String detailJson = mapper.writeValueAsString(detail);
        OtherStockInService.DocDetail restored = mapper.readValue(detailJson, OtherStockInService.DocDetail.class);
        assertThat(restored.header().getId()).isEqualTo(1874512345678901248L);
        assertThat(restored.header().getTotalAmount()).isEqualByComparingTo("5000.00");
        assertThat(restored.lines()).hasSize(1);
    }
}
