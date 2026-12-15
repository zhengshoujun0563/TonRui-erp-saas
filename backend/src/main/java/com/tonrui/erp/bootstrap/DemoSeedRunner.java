package com.tonrui.erp.bootstrap;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.master.entity.MstSkuCategory;
import com.tonrui.erp.master.entity.MstUnit;
import com.tonrui.erp.master.entity.MstWarehouse;
import com.tonrui.erp.master.mapper.MstSkuCategoryMapper;
import com.tonrui.erp.master.mapper.MstUnitMapper;
import com.tonrui.erp.master.mapper.MstWarehouseMapper;
import com.tonrui.erp.platform.entity.PltTenant;
import com.tonrui.erp.platform.entity.PltUser;
import com.tonrui.erp.platform.entity.SysBook;
import com.tonrui.erp.platform.entity.SysTenantMember;
import com.tonrui.erp.platform.mapper.PltTenantMapper;
import com.tonrui.erp.platform.mapper.PltUserMapper;
import com.tonrui.erp.platform.mapper.SysBookMapper;
import com.tonrui.erp.platform.mapper.SysTenantMemberMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * S0 步行骨架演示种子：幂等初始化双租户（XCTR 宣城桐瑞 & DEMO_B 对照企业），用于本地联调与双租户隔离验收。
 */
@Component
@ConditionalOnProperty(name = "tonrui.demo-seed.enabled", havingValue = "true", matchIfMissing = true)
public class DemoSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoSeedRunner.class);

    private final PltTenantMapper tenantMapper;
    private final PltUserMapper userMapper;
    private final SysTenantMemberMapper memberMapper;
    private final SysBookMapper bookMapper;
    private final MstWarehouseMapper warehouseMapper;
    private final MstUnitMapper unitMapper;
    private final MstSkuCategoryMapper categoryMapper;
    private final PasswordEncoder passwordEncoder;

    public DemoSeedRunner(PltTenantMapper tenantMapper,
                          PltUserMapper userMapper,
                          SysTenantMemberMapper memberMapper,
                          SysBookMapper bookMapper,
                          MstWarehouseMapper warehouseMapper,
                          MstUnitMapper unitMapper,
                          MstSkuCategoryMapper categoryMapper,
                          PasswordEncoder passwordEncoder) {
        this.tenantMapper = tenantMapper;
        this.userMapper = userMapper;
        this.memberMapper = memberMapper;
        this.bookMapper = bookMapper;
        this.warehouseMapper = warehouseMapper;
        this.unitMapper = unitMapper;
        this.categoryMapper = categoryMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        TenantContextHolder.runIgnoringTenant(() -> {
            seedTenant(1001L, "XCTR", "宣城桐瑞商贸有限公司", 2001L, "admin_a", "桐瑞管理员", 3001L, 4001L, "WH-A", "合肥总仓");
            seedTenant(1002L, "DEMO_B", "对照企业科技有限公司", 2002L, "admin_b", "对照管理员", 3002L, 4002L, "WH-B", "芜湖总仓");
        });
        log.info("S0 demo dual-tenant seed ready: XCTR(admin_a / Admin@123) & DEMO_B(admin_b / Admin@123)");
    }

    private void seedTenant(Long tenantId, String tenantCode, String tenantName,
                            Long userId, String username, String displayName,
                            Long memberId, Long bookId, String whCode, String whName) {
        if (tenantMapper.selectOne(new LambdaQueryWrapper<PltTenant>().eq(PltTenant::getTenantCode, tenantCode)) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        PltTenant tenant = new PltTenant();
        tenant.setId(tenantId);
        tenant.setTenantCode(tenantCode);
        tenant.setTenantName(tenantName);
        tenant.setTaxpayerType("GENERAL");
        tenant.setMaxSeats(20);
        tenant.setStatus("ACTIVE");
        tenant.setExpireAt(now.plusYears(5));
        tenant.setCreatedAt(now);
        tenant.setUpdatedAt(now);
        tenantMapper.insert(tenant);

        PltUser user = new PltUser();
        user.setId(userId);
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode("Admin@123"));
        user.setDisplayName(displayName);
        user.setFailedLoginCount(0);
        user.setStatus("ENABLED");
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userMapper.insert(user);

        SysTenantMember member = new SysTenantMember();
        member.setId(memberId);
        member.setTenantId(tenantId);
        member.setUserId(userId);
        member.setMemberName(displayName);
        member.setIsOwner(true);
        member.setStatus("ENABLED");
        member.setCreatedAt(now);
        member.setUpdatedAt(now);
        memberMapper.insert(member);

        SysBook book = new SysBook();
        book.setId(bookId);
        book.setTenantId(tenantId);
        book.setBookCode("MAIN");
        book.setBookName(tenantName + "主账套");
        book.setInitStatus("ENABLED");
        book.setCurrencyCode("CNY");
        book.setVersion(0);
        book.setCreatedAt(now);
        book.setUpdatedAt(now);
        bookMapper.insert(book);

        MstWarehouse wh = new MstWarehouse();
        wh.setId(bookId * 10 + 1);
        wh.setTenantId(tenantId);
        wh.setBookId(bookId);
        wh.setWarehouseCode(whCode);
        wh.setWarehouseName(whName);
        wh.setStatus("ENABLED");
        wh.setCreatedAt(now);
        wh.setUpdatedAt(now);
        warehouseMapper.insert(wh);

        MstUnit unit = new MstUnit();
        unit.setId(bookId * 10 + 2);
        unit.setTenantId(tenantId);
        unit.setBookId(bookId);
        unit.setUnitCode("PCS");
        unit.setUnitName("件");
        unit.setStatus("ENABLED");
        unit.setCreatedAt(now);
        unitMapper.insert(unit);

        MstSkuCategory cat = new MstSkuCategory();
        cat.setId(bookId * 10 + 3);
        cat.setTenantId(tenantId);
        cat.setBookId(bookId);
        cat.setParentId(0L);
        cat.setCategoryCode("DEFAULT");
        cat.setCategoryName("默认商品分类");
        cat.setSortOrder(1);
        cat.setCreatedAt(now);
        categoryMapper.insert(cat);
    }
}
