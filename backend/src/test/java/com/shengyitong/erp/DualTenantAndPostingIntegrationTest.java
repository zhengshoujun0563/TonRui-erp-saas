package com.shengyitong.erp;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * L3 集成与多租户红队隔离测试（MySQL 8.4 + 6 份 Flyway 迁移全量验收）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class DualTenantAndPostingIntegrationTest {

    @Container
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4")
            .withDatabaseName("set_erp_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        // 集成测试不依赖外部 Redis，使用内存 Servlet Session 验证服务端双租户隔离与 MySQL 事务
        registry.add("spring.autoconfigure.exclude", () ->
                "org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration," +
                "org.springframework.boot.data.redis.autoconfigure.DataRedisRepositoriesAutoConfiguration," +
                "org.springframework.boot.data.redis.autoconfigure.health.DataRedisHealthContributorAutoConfiguration," +
                "org.springframework.boot.session.data.redis.autoconfigure.SessionDataRedisAutoConfiguration," +
                "org.springframework.boot.session.autoconfigure.SessionAutoConfiguration");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void dualTenantIsolationAndOtherStockInPostingLifecycle() throws Exception {
        // 1. 租户 A (DEMO_A) 与 租户 B (DEMO_B) 同库登录
        MockHttpSession sessionA = login("DEMO_A", "admin_a", "Admin@123");
        MockHttpSession sessionB = login("DEMO_B", "admin_b", "Admin@123");

        // 2. 租户 A 新建商品（categoryId=40013, unitId=40012 来自 DemoSeedRunner）
        MvcResult createSkuRes = mockMvc.perform(post("/api/v1/skus")
                        .session(sessionA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skuCode": "SKU-A-001",
                                  "skuName": "304不锈钢螺丝",
                                  "spec": "M6*20",
                                  "categoryId": "40013",
                                  "baseUnitId": "40012",
                                  "refPurchasePrice": "50.000000",
                                  "refSalePrice": "80.000000"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andReturn();
        String skuIdA = objectMapper.readTree(createSkuRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // 3. 红队验证：租户 B 越权读取或停用租户 A 的商品必须返回 404
        mockMvc.perform(get("/api/v1/skus/" + skuIdA).session(sessionB))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/skus/" + skuIdA + "/disable").session(sessionB))
                .andExpect(status().isNotFound());

        // 4. 租户 A 创建其他入库单草稿（warehouseId=40011）
        MvcResult docRes = mockMvc.perform(post("/api/v1/other-stock-ins")
                        .session(sessionA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bizDate": "2026-12-15",
                                  "warehouseId": "40011",
                                  "reasonEnumCode": "GIFT_IN",
                                  "remark": "S0步行骨架首单",
                                  "lines": [
                                    {
                                      "skuId": "%s",
                                      "unitId": "40012",
                                      "qty": "100.0000",
                                      "unitCost": "50.000000"
                                    }
                                  ]
                                }
                                """.formatted(skuIdA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.header.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.header.totalAmount").value("5000.00"))
                .andReturn();
        String docIdA = objectMapper.readTree(docRes.getResponse().getContentAsString())
                .path("data").path("header").path("id").asText();

        // 5. 红队验证：租户 B 越权查看或过账租户 A 的单据必须 404
        mockMvc.perform(get("/api/v1/other-stock-ins/" + docIdA).session(sessionB))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/other-stock-ins/" + docIdA + "/post")
                        .session(sessionB)
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());

        // 6. 租户 A 过账 + 相同 Idempotency-Key 重放验证幂等防重（不会双倍加库存！）
        String postIdemKey = UUID.randomUUID().toString();
        mockMvc.perform(post("/api/v1/other-stock-ins/" + docIdA + "/post")
                        .session(sessionA)
                        .header("Idempotency-Key", postIdemKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.header.status").value("POSTED"));

        mockMvc.perform(post("/api/v1/other-stock-ins/" + docIdA + "/post")
                        .session(sessionA)
                        .header("Idempotency-Key", postIdemKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.header.status").value("POSTED"));

        // 7. 校验现存量仅增加一次（100 @ 50 = 5000），且已过账单据禁止删除
        MvcResult balRes = mockMvc.perform(get("/api/v1/stock-balances").session(sessionA))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode bal = objectMapper.readTree(balRes.getResponse().getContentAsString()).path("data").get(0);
        assertThat(bal.path("onHandQty").asText()).isEqualTo("100.0000");
        assertThat(bal.path("totalCost").asText()).isEqualTo("5000.00");

        mockMvc.perform(delete("/api/v1/other-stock-ins/" + docIdA).session(sessionA))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_POSTED_DOC_DELETE_FORBIDDEN"));

        // 8. 反审核回冲库存归零，再允许将草稿移入回收站
        mockMvc.perform(post("/api/v1/other-stock-ins/" + docIdA + "/unpost")
                        .session(sessionA)
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.header.status").value("DRAFT"));

        mockMvc.perform(delete("/api/v1/other-stock-ins/" + docIdA).session(sessionA))
                .andExpect(status().isOk());
    }

    private MockHttpSession login(String tenantCode, String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tenantCode":"%s","username":"%s","password":"%s"}
                                """.formatted(tenantCode, username, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }
}
