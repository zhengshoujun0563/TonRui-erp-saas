package com.tonrui.erp.bootstrap;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tonrui.erp.common.config.TenantBootstrapHook;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.master.entity.MstPartner;
import com.tonrui.erp.master.entity.MstSkuCategory;
import com.tonrui.erp.master.entity.MstUnit;
import com.tonrui.erp.master.entity.MstWarehouse;
import com.tonrui.erp.master.mapper.MstPartnerMapper;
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
import com.tonrui.erp.platform.service.RbacService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * S0 + S1 演示种子：幂等初始化演示租户（XCTR 宣城桐瑞、DEMO_B 对照企业、INIT_DEMO 待建账企业），
 * 自动补齐预置角色、系统配置、基础档案（部门/员工/仓库/单位/客户/供应商/结算账户）。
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
    private final MstPartnerMapper partnerMapper;
    private final RbacService rbacService;
    private final List<TenantBootstrapHook> bootstrapHooks;
    private final PasswordEncoder passwordEncoder;

    public DemoSeedRunner(PltTenantMapper tenantMapper,
                          PltUserMapper userMapper,
                          SysTenantMemberMapper memberMapper,
                          SysBookMapper bookMapper,
                          MstWarehouseMapper warehouseMapper,
                          MstUnitMapper unitMapper,
                          MstSkuCategoryMapper categoryMapper,
                          MstPartnerMapper partnerMapper,
                          RbacService rbacService,
                          List<TenantBootstrapHook> bootstrapHooks,
                          PasswordEncoder passwordEncoder) {
        this.tenantMapper = tenantMapper;
        this.userMapper = userMapper;
        this.memberMapper = memberMapper;
        this.bookMapper = bookMapper;
        this.warehouseMapper = warehouseMapper;
        this.unitMapper = unitMapper;
        this.categoryMapper = categoryMapper;
        this.partnerMapper = partnerMapper;
        this.rbacService = rbacService;
        this.bootstrapHooks = bootstrapHooks;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        TenantContextHolder.runIgnoringTenant(() -> {
            seedTenant(1001L, "XCTR", "宣城桐瑞商贸有限公司", 2001L, "admin_a", "桐瑞管理员", 3001L, 4001L, "WH-A", "合肥总仓", "ENABLED");
            seedTenant(1002L, "DEMO_B", "对照企业科技有限公司", 2002L, "admin_b", "对照管理员", 3002L, 4002L, "WH-B", "芜湖总仓", "ENABLED");
            seedTenant(1003L, "INIT_DEMO", "新开张商贸示范账套", 2003L, "admin_init", "示范账套老板", 3003L, 4003L, "WH-INIT", "示范主仓", "UNINITIALIZED");
        });
        log.info("Demo tenants ready: XCTR(admin_a) / DEMO_B(admin_b) / INIT_DEMO(admin_init), password=Admin@123");
    }

    private void seedTenant(Long tenantId, String tenantCode, String tenantName,
                            Long userId, String username, String displayName,
                            Long memberId, Long bookId, String whCode, String whName, String initStatus) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        PltTenant existing = tenantMapper.selectOne(new LambdaQueryWrapper<PltTenant>().eq(PltTenant::getTenantCode, tenantCode));
        if (existing == null) {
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
            user.setStatus("ACTIVE");
            user.setCreatedAt(now);
            user.setUpdatedAt(now);
            userMapper.insert(user);

            SysTenantMember member = new SysTenantMember();
            member.setId(memberId);
            member.setTenantId(tenantId);
            member.setUserId(userId);
            member.setSeatType("STANDARD");
            member.setIsOwner(true);
            member.setStatus("ACTIVE");
            member.setCreatedAt(now);
            member.setUpdatedAt(now);
            memberMapper.insert(member);

            SysBook book = new SysBook();
            book.setId(bookId);
            book.setTenantId(tenantId);
            book.setBookCode("MAIN");
            book.setBookName(tenantName + "主账套");
            book.setInitStatus(initStatus);
            book.setStatus("ACTIVE");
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
            wh.setIsDefault(true);
            wh.setStatus("ENABLED");
            wh.setCreatedAt(now);
            wh.setUpdatedAt(now);
            warehouseMapper.insert(wh);

            MstUnit unit = new MstUnit();
            unit.setId(bookId * 10 + 2);
            unit.setTenantId(tenantId);
            unit.setBookId(bookId);
            unit.setUnitName("件");
            unit.setDecimalScale(4);
            unit.setStatus("ENABLED");
            unit.setCreatedAt(now);
            unit.setUpdatedAt(now);
            unitMapper.insert(unit);

            MstSkuCategory cat = new MstSkuCategory();
            cat.setId(bookId * 10 + 3);
            cat.setTenantId(tenantId);
            cat.setBookId(bookId);
            cat.setParentId(0L);
            cat.setCategoryCode("DEFAULT");
            cat.setCategoryName("默认商品分类");
            cat.setSortOrder(1);
            cat.setStatus("ENABLED");
            cat.setCreatedAt(now);
            cat.setUpdatedAt(now);
            categoryMapper.insert(cat);
        }

        // 无论租户是否已存在，均幂等补齐 S1 角色权限、系统配置、基础档案种子
        rbacService.seedPresetRoles(tenantId, bookId, memberId);
        for (TenantBootstrapHook hook : bootstrapHooks) {
            hook.onTenantBookCreated(tenantId, bookId, memberId, displayName);
        }

        // 为 XCTR / INIT_DEMO 补齐两个示例往来单位（幂等）
        if ("XCTR".equals(tenantCode) || "INIT_DEMO".equals(tenantCode)) {
            if (partnerMapper.selectCount(new LambdaQueryWrapper<MstPartner>().eq(MstPartner::getBookId, bookId)) == 0) {
                MstPartner cust = new MstPartner();
                cust.setTenantId(tenantId);
                cust.setBookId(bookId);
                cust.setPartnerCode("KH-0001");
                cust.setPartnerName("宣城百货经销部");
                cust.setPartnerRole("CUSTOMER");
                cust.setContactName("李经理");
                cust.setContactMobile("13805638801");
                cust.setAddress("安徽省宣城市宣州区叠嶂西路88号");
                cust.setCustomerLevelEnum("VIP");
                cust.setPaymentTermEnum("MONTH_30");
                cust.setCreditLimit(new BigDecimal("100000.00"));
                cust.setStatus("ENABLED");
                cust.setVersion(0);
                cust.setCreatedBy(memberId);
                cust.setCreatedAt(now);
                cust.setUpdatedAt(now);
                partnerMapper.insert(cust);

                MstPartner sup = new MstPartner();
                sup.setTenantId(tenantId);
                sup.setBookId(bookId);
                sup.setPartnerCode("GYS-0001");
                sup.setPartnerName("合肥华润食品厂");
                sup.setPartnerRole("SUPPLIER");
                sup.setContactName("王厂长");
                sup.setContactMobile("13955106602");
                sup.setAddress("安徽省合肥市经开区繁华大道168号");
                sup.setPaymentTermEnum("CASH");
                sup.setCreditLimit(BigDecimal.ZERO);
                sup.setStatus("ENABLED");
                sup.setVersion(0);
                sup.setCreatedBy(memberId);
                sup.setCreatedAt(now);
                sup.setUpdatedAt(now);
                partnerMapper.insert(sup);
            }
        }
    }
}
