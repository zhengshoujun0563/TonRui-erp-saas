package com.shengyitong.erp;

import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.system.service.CodeGeneratorService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * S1 全量验收集成测试：
 * 平台开通租户 -> RBAC 权限保护与强踢即时失效 -> 16 线程并发取号零重号 -> 模板核心字段保护 ->
 * 三类期初 + Apache POI Excel 预校验导入 -> 单事务幂等正式启用与平账核验 -> 启用后锁定拦截 -> 回收站恢复与清理。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class S1SystemAndOpeningInitIntegrationTest {

    @Container
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4")
            .withDatabaseName("set_erp_s1_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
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

    @Autowired
    private CodeGeneratorService codeGeneratorService;

    @Test
    void fullS1LifecyclePlatformRbacCodeGenOpeningInitAndRecycleBin() throws Exception {
        // 1. 平台登录并一键开通全新租户 TENANT_C (UNINITIALIZED)
        MockHttpSession sessionAdmin = login("PLATFORM", "platform_admin", "Admin@123");
        MvcResult provisionRes = mockMvc.perform(post("/api/v1/platform/tenants")
                        .session(sessionAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tenantCode": "T_S1_C",
                                  "tenantName": "徽州示范商贸有限公司",
                                  "taxpayerType": "GENERAL",
                                  "maxSeats": 10,
                                  "ownerUsername": "boss_c",
                                  "ownerDisplayName": "陈老板",
                                  "ownerPassword": "Password@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookInitStatus").value("UNINITIALIZED"))
                .andReturn();

        JsonNode provData = objectMapper.readTree(provisionRes.getResponse().getContentAsString()).path("data");
        Long tenantIdC = provData.path("tenantId").asLong();
        Long bookIdC = provData.path("bookId").asLong();
        Long ownerMemberIdC = provData.path("ownerMemberId").asLong();

        // 2. 新租户老板登录
        MockHttpSession sessionBoss = login("T_S1_C", "boss_c", "Password@123");

        // 3. RBAC 权限防线：老板角色不可修改 + 禁止撤销最后一个老板 + 强踢子账号立刻失效
        MvcResult rolesRes = mockMvc.perform(get("/api/v1/system/roles").session(sessionBoss))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode rolesArr = objectMapper.readTree(rolesRes.getResponse().getContentAsString()).path("data");
        Long bossRoleId = null;
        Long salesRoleId = null;
        for (JsonNode r : rolesArr) {
            if ("BOSS".equals(r.path("roleCode").asText())) bossRoleId = r.path("id").asLong();
            if ("SALES".equals(r.path("roleCode").asText())) salesRoleId = r.path("id").asLong();
        }
        assertThat(bossRoleId).isNotNull();
        assertThat(salesRoleId).isNotNull();

        // 3a) 修改 BOSS 角色 -> 422 ERR_IMMUTABLE_ROLE
        mockMvc.perform(put("/api/v1/system/roles/" + bossRoleId)
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "roleName": "被篡改老板", "permCodes": [] }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_IMMUTABLE_ROLE"));

        // 3b) 撤销最后一个老板 -> 422 ERR_LAST_OWNER_PROTECTED
        mockMvc.perform(put("/api/v1/system/members/" + ownerMemberIdC + "/roles")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleIds\": [" + salesRoleId + "]}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_LAST_OWNER_PROTECTED"));

        // 3c) 新增销售子账号 -> 登录 -> 老板强踢 -> 原 Session 立即 401
        MvcResult addMemRes = mockMvc.perform(post("/api/v1/system/members")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "sales_c1",
                                  "displayName": "王销售",
                                  "password": "User@1234",
                                  "roleIds": [%d]
                                }
                                """.formatted(salesRoleId)))
                .andExpect(status().isOk())
                .andReturn();
        Long salesMemberId = objectMapper.readTree(addMemRes.getResponse().getContentAsString()).path("data").path("memberId").asLong();

        MockHttpSession sessionSales = login("T_S1_C", "sales_c1", "User@1234");
        mockMvc.perform(get("/api/v1/auth/me").session(sessionSales)).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/sessions/" + salesMemberId + "/kick").session(sessionBoss))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auth/me").session(sessionSales))
                .andExpect(status().isUnauthorized());

        // 4. 16 线程并发编码引擎压测：零重号、全部严格唯一
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Callable<String>> tasks = new ArrayList<>();
        TenantContext ctxC = new TenantContext(1L, ownerMemberIdC, "陈老板", tenantIdC, "T_S1_C", "徽州示范商贸有限公司",
                bookIdC, Set.of("BOSS"), Set.of(), true, true, true, true);
        LocalDate bizDay = LocalDate.of(2026, 12, 15);
        for (int i = 0; i < 16; i++) {
            tasks.add(() -> {
                TenantContextHolder.set(ctxC);
                try {
                    return codeGeneratorService.nextCode("DOCUMENT", "INV_OTHER_IN", bizDay);
                } finally {
                    TenantContextHolder.clear();
                }
            });
        }
        List<Future<String>> futures = pool.invokeAll(tasks);
        pool.shutdown();
        Set<String> codes = ConcurrentHashMap.newKeySet();
        for (Future<String> f : futures) {
            codes.add(f.get());
        }
        assertThat(codes).hasSize(16);

        // 5. 单据模板核心字段保护：试图隐藏 sku_id 必须 422 ERR_CORE_FIELD_PROTECTED
        mockMvc.perform(put("/api/v1/system/doc-templates/INV_OTHER_IN")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fields": [
                                    { "section": "BODY", "fieldKey": "skuId", "displayName": "商品", "visible": false, "required": false, "readonly": false, "sortOrder": 1 }
                                  ]
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_CORE_FIELD_PROTECTED"));

        // 6. 为租户 C 准备商品、客户、供应商（均自动取编码）
        JsonNode warehouses = objectMapper.readTree(mockMvc.perform(get("/api/v1/warehouses").session(sessionBoss))
                .andReturn().getResponse().getContentAsString()).path("data");
        Long whId = warehouses.get(0).path("id").asLong();
        String whCode = warehouses.get(0).path("warehouseCode").asText();

        JsonNode units = objectMapper.readTree(mockMvc.perform(get("/api/v1/units").session(sessionBoss))
                .andReturn().getResponse().getContentAsString()).path("data");
        Long unitId = units.get(0).path("id").asLong();

        JsonNode cats = objectMapper.readTree(mockMvc.perform(get("/api/v1/sku-categories").session(sessionBoss))
                .andReturn().getResponse().getContentAsString()).path("data");
        Long catId = cats.get(0).path("id").asLong();

        JsonNode accounts = objectMapper.readTree(mockMvc.perform(get("/api/v1/accounts").session(sessionBoss))
                .andReturn().getResponse().getContentAsString()).path("data");
        Long cashAccId = accounts.get(0).path("id").asLong();
        Long bankAccId = accounts.get(1).path("id").asLong();

        JsonNode skuNode = objectMapper.readTree(mockMvc.perform(post("/api/v1/skus")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skuCode": "SKU-INIT-01",
                                  "skuName": "示范市特色绿茶礼盒",
                                  "categoryId": %d,
                                  "baseUnitId": %d,
                                  "refPurchasePrice": 60.00,
                                  "refSalePrice": 120.00
                                }
                                """.formatted(catId, unitId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data");
        Long skuId = skuNode.path("id").asLong();

        Long custId = objectMapper.readTree(mockMvc.perform(post("/api/v1/partners")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "partnerCode": "KH-T0", "partnerName": "甲客户商行", "partnerRole": "CUSTOMER", "contactMobile": "13800138000" }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        Long supId = objectMapper.readTree(mockMvc.perform(post("/api/v1/partners")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "partnerCode": "GYS-T0", "partnerName": "乙茶厂供应商", "partnerRole": "SUPPLIER" }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        // 7. Apache POI Excel 期初导入测试：先传带非法编码的 Excel -> 整批 422 拒绝不落库
        byte[] badExcel = buildInventoryExcel(new String[][]{
                {whCode, "NOT_EXIST_SKU", "100", "50.00", "坏行"}
        });
        mockMvc.perform(multipart("/api/v1/system/init/import/INVENTORY")
                        .file(new MockMultipartFile("file", "bad.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", badExcel))
                        .session(sessionBoss))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.data.errors.length()").value(1));

        // 7b) 上传合法库存期初 Excel：100 × 60.00 = 6000.00
        byte[] goodExcel = buildInventoryExcel(new String[][]{
                {whCode, "SKU-INIT-01", "100", "60.00", "T0库存期初"}
        });
        mockMvc.perform(multipart("/api/v1/system/init/import/INVENTORY")
                        .file(new MockMultipartFile("file", "good.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", goodExcel))
                        .session(sessionBoss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.importedCount").value(1));

        // 7c) 保存往来期初（应收 12000 + 应付 8000）与资金期初（现金 20000 + 银行 180000）
        mockMvc.perform(put("/api/v1/system/init/partner")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  { "partnerId": %d, "direction": "AR", "initAmount": 12000.00, "remark": "期初应收" },
                                  { "partnerId": %d, "direction": "AP", "initAmount": 8000.00, "remark": "期初应付" }
                                ]
                                """.formatted(custId, supId)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/system/init/cash")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  { "accountId": %d, "initBalance": 20000.00, "remark": "现金期初" },
                                  { "accountId": %d, "initBalance": 180000.00, "remark": "对公期初" }
                                ]
                                """.formatted(cashAccId, bankAccId)))
                .andExpect(status().isOk());

        // 8. 核验试算汇总
        mockMvc.perform(get("/api/v1/system/init/trial-balance").session(sessionBoss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.initStatus").value("DRAFT_INIT"))
                .andExpect(jsonPath("$.data.inventoryTotalCost").value(6000.0))
                .andExpect(jsonPath("$.data.arTotal").value(12000.0))
                .andExpect(jsonPath("$.data.apTotal").value(8000.0))
                .andExpect(jsonPath("$.data.cashTotalBalance").value(200000.0));

        // 9. 单事务幂等正式启用（截止日 2026-11-30），并用同 Idempotency-Key 重放验证不重复记账
        String enableKey = UUID.randomUUID().toString();
        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(post("/api/v1/system/init/enable")
                            .session(sessionBoss)
                            .header("Idempotency-Key", enableKey)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"initCutoffDate\": \"2026-11-30\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.initStatus").value("ENABLED"))
                    .andExpect(jsonPath("$.data.lockedUntilDate").value("2026-11-30"));
        }

        // 核验正式台账金额绝对准确且无重复落账
        mockMvc.perform(get("/api/v1/stock-balances").session(sessionBoss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].onHandQty").value(100.0))
                .andExpect(jsonPath("$.data[0].totalCost").value(6000.0));

        mockMvc.perform(get("/api/v1/system/init/ledger-check/ar-ap-bills").session(sessionBoss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        mockMvc.perform(get("/api/v1/system/init/ledger-check/account-balances").session(sessionBoss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        // 10. 启用后防线：
        // 10a) 修改期初 -> 422 ERR_BOOK_ALREADY_ENABLED
        mockMvc.perform(put("/api/v1/system/init/cash")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_BOOK_ALREADY_ENABLED"));

        // 10b) 修改 AFTER_INIT 冻结选项 -> 422 ERR_OPTION_LOCKED_AFTER_INIT
        mockMvc.perform(put("/api/v1/system/options")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"options\": {\"costing_method\": \"FIFO\"}}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_OPTION_LOCKED_AFTER_INIT"));

        // 10c) 倒签期初截止日及之前的单据 -> 422 ERR_PERIOD_LOCKED
        mockMvc.perform(post("/api/v1/other-stock-ins")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bizDate": "2026-11-30",
                                  "warehouseId": %d,
                                  "reasonEnumCode": "GIFT_IN",
                                  "lines": [{ "skuId": %d, "unitId": %d, "qty": 5, "unitCost": 60.00 }]
                                }
                                """.formatted(whId, skuId, unitId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_PERIOD_LOCKED"));

        // 11. 回收站完整闭环：开账日(2026-12-01)草稿软删进站 -> 恢复回草稿 -> 再进站 -> 彻底清理
        Long draftDocId = objectMapper.readTree(mockMvc.perform(post("/api/v1/other-stock-ins")
                        .session(sessionBoss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bizDate": "2026-12-01",
                                  "warehouseId": %d,
                                  "reasonEnumCode": "GIFT_IN",
                                  "lines": [{ "skuId": %d, "unitId": %d, "qty": 5, "unitCost": 60.00 }]
                                }
                                """.formatted(whId, skuId, unitId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data").path("header").path("id").asLong();

        mockMvc.perform(delete("/api/v1/other-stock-ins/" + draftDocId).session(sessionBoss))
                .andExpect(status().isOk());

        Long recycleId = objectMapper.readTree(mockMvc.perform(get("/api/v1/recycle-bin").session(sessionBoss))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andReturn().getResponse().getContentAsString())
                .path("data").get(0).path("id").asLong();

        // 恢复回草稿
        mockMvc.perform(post("/api/v1/recycle-bin/" + recycleId + "/restore").session(sessionBoss))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/other-stock-ins/" + draftDocId).session(sessionBoss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.header.status").value("DRAFT"));

        // 再次软删并彻底清理
        mockMvc.perform(delete("/api/v1/other-stock-ins/" + draftDocId).session(sessionBoss))
                .andExpect(status().isOk());
        Long recycleId2 = objectMapper.readTree(mockMvc.perform(get("/api/v1/recycle-bin").session(sessionBoss))
                        .andReturn().getResponse().getContentAsString())
                .path("data").get(0).path("id").asLong();

        mockMvc.perform(delete("/api/v1/recycle-bin/" + recycleId2 + "/purge").session(sessionBoss))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/other-stock-ins/" + draftDocId).session(sessionBoss))
                .andExpect(status().isNotFound());
    }

    private MockHttpSession login(String tenantCode, String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tenantCode": "%s", "username": "%s", "password": "%s" }
                                """.formatted(tenantCode, username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    private byte[] buildInventoryExcel(String[][] rows) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("INVENTORY_INIT");
            Row hr = sheet.createRow(0);
            hr.createCell(0).setCellValue("仓库编码");
            hr.createCell(1).setCellValue("商品编码");
            hr.createCell(2).setCellValue("期初数量");
            hr.createCell(3).setCellValue("期初单位成本");
            hr.createCell(4).setCellValue("备注");
            for (int i = 0; i < rows.length; i++) {
                Row r = sheet.createRow(i + 1);
                for (int j = 0; j < rows[i].length; j++) {
                    r.createCell(j).setCellValue(rows[i][j]);
                }
            }
            wb.write(bos);
            return bos.toByteArray();
        }
    }
}
