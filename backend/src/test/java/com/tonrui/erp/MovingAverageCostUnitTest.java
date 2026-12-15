package com.tonrui.erp;

import com.tonrui.erp.common.config.JacksonConfig;
import com.tonrui.erp.inventory.service.StockLedgerService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
    void jacksonSerializesSnowflakeLongAndBigDecimalAsStrings() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jsonMapperBuilderCustomizer().customize(builder);
        JsonMapper mapper = builder.build();

        String json = mapper.writeValueAsString(Map.of(
                "id", 1874512345678901248L,
                "amount", new BigDecimal("53.333333")
        ));

        assertThat(json).contains("\"1874512345678901248\"");
        assertThat(json).contains("\"53.333333\"");
    }
}
