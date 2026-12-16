package com.shengyitong.erp.master.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.config.TenantBootstrapHook;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.master.entity.*;
import com.shengyitong.erp.master.mapper.*;
import com.shengyitong.erp.system.service.CodeGeneratorService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * 扩展基础信息档案服务（项目 / 地区 / 品牌 / 收入类型 / 费用类型 / 往来单位商品编码 / 物流快递）。
 */
@Service
public class ExtendedMasterDataService implements TenantBootstrapHook {

    private final MstProjectMapper projectMapper;
    private final MstRegionMapper regionMapper;
    private final MstBrandMapper brandMapper;
    private final MstIncomeTypeMapper incomeTypeMapper;
    private final MstExpenseTypeMapper expenseTypeMapper;
    private final MstPartnerSkuCodeMapper partnerSkuCodeMapper;
    private final MstLogisticsBranchMapper logisticsBranchMapper;
    private final AuditLogService auditLogService;
    private final CodeGeneratorService codeGeneratorService;

    public ExtendedMasterDataService(MstProjectMapper projectMapper,
                                     MstRegionMapper regionMapper,
                                     MstBrandMapper brandMapper,
                                     MstIncomeTypeMapper incomeTypeMapper,
                                     MstExpenseTypeMapper expenseTypeMapper,
                                     MstPartnerSkuCodeMapper partnerSkuCodeMapper,
                                     MstLogisticsBranchMapper logisticsBranchMapper,
                                     AuditLogService auditLogService,
                                     CodeGeneratorService codeGeneratorService) {
        this.projectMapper = projectMapper;
        this.regionMapper = regionMapper;
        this.brandMapper = brandMapper;
        this.incomeTypeMapper = incomeTypeMapper;
        this.expenseTypeMapper = expenseTypeMapper;
        this.partnerSkuCodeMapper = partnerSkuCodeMapper;
        this.logisticsBranchMapper = logisticsBranchMapper;
        this.auditLogService = auditLogService;
        this.codeGeneratorService = codeGeneratorService;
    }

    @Override
    @Transactional
    public void onTenantBookCreated(Long tenantId, Long bookId, Long ownerMemberId, String ownerName) {
        seedDefaults(tenantId, bookId);
    }

    public void seedDefaults(Long tenantId, Long bookId) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        seedRegions(tenantId, bookId, now);
        seedIncomeTypes(tenantId, bookId, now);
        seedExpenseTypes(tenantId, bookId, now);
    }

    private void seedRegions(Long tenantId, Long bookId, LocalDateTime now) {
        Long cnt = regionMapper.selectCount(new LambdaQueryWrapper<MstRegion>().eq(MstRegion::getBookId, bookId));
        if (cnt != null && cnt > 0) return;
        MstRegion root = new MstRegion();
        root.setTenantId(tenantId);
        root.setBookId(bookId);
        root.setParentCode(null);
        root.setRegionCode("default");
        root.setRegionName("全部地区(系统预置)");
        root.setRegionLevel("AREA");
        root.setSortOrder(0);
        root.setIsPreset(true);
        root.setStatus("ENABLED");
        root.setVersion(0);
        root.setCreatedAt(now);
        root.setUpdatedAt(now);
        regionMapper.insert(root);
    }

    private void seedIncomeTypes(Long tenantId, Long bookId, LocalDateTime now) {
        Long cnt = incomeTypeMapper.selectCount(new LambdaQueryWrapper<MstIncomeType>().eq(MstIncomeType::getBookId, bookId));
        if (cnt != null && cnt > 0) return;
        String[][] defs = {
                {"BZW", "包装物租金收入", "包装物租金收入"},
                {"GDZCZJ", "固定资产租金收入", "固定资产租金收入"},
                {"LX", "利息收入", "利息收入"},
                {"YSBZJYJJK", "保证金/押金", "保证金/押金"},
                {"YSTJ", "应收调减", "应收调减"},
                {"YSTZ", "应收调增", "应收调增"}
        };
        for (String[] d : defs) {
            MstIncomeType it = new MstIncomeType();
            it.setTenantId(tenantId);
            it.setBookId(bookId);
            it.setIncomeCode(d[0]);
            it.setIncomeName(d[1]);
            it.setCategoryName("00 未分类");
            it.setTaxRate(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            it.setRemark(d[2]);
            it.setStatus("ENABLED");
            it.setVersion(0);
            it.setCreatedAt(now);
            it.setUpdatedAt(now);
            incomeTypeMapper.insert(it);
        }
    }

    private void seedExpenseTypes(Long tenantId, Long bookId, LocalDateTime now) {
        Long cnt = expenseTypeMapper.selectCount(new LambdaQueryWrapper<MstExpenseType>().eq(MstExpenseType::getBookId, bookId));
        if (cnt != null && cnt > 0) return;
        Object[][] defs = {
                {"BGYP", "办公用品费", "02 管理费用", "0.00", false},
                {"BZF", "包装费", "01 销售费用", "0.00", false},
                {"CCKYF", "车船客运费", "02 管理费用", "3.00", false},
                {"CGBZF", "采购包装费", "20 采购费用", "0.00", true},
                {"CGYF", "采购运费", "20 采购费用", "0.00", true},
                {"CGZXF", "采购装卸费", "20 采购费用", "0.00", true},
                {"CLF", "差旅费", "02 管理费用", "0.00", false},
                {"GGXCF", "广告宣传费", "01 销售费用", "0.00", false},
                {"HTKYF", "航空铁路客运费", "02 管理费用", "9.00", false},
                {"HYF", "会议费", "02 管理费用", "0.00", false},
                {"JTF", "交通费", "02 管理费用", "0.00", false},
                {"KBF", "开办费", "02 管理费用", "0.00", false},
                {"LBF", "劳保费", "02 管理费用", "0.00", false},
                {"LXZC", "利息支出", "03 财务费用", "0.00", false},
                {"PXF", "培训费", "02 管理费用", "0.00", false},
                {"SDF", "水电费", "02 管理费用", "0.00", false},
                {"SXF", "手续费", "03 财务费用", "0.00", false},
                {"TXF", "通讯费", "02 管理费用", "0.00", false},
                {"WYF", "物业费", "02 管理费用", "0.00", false},
                {"XLF", "修理费", "02 管理费用", "0.00", false},
                {"YF", "运费", "01 销售费用", "0.00", false},
                {"YFTJ", "应付调减", "00 未分类", "0.00", false},
                {"YFTZ", "应付调增", "00 未分类", "0.00", false},
                {"ZDF", "招待费", "01 销售费用", "0.00", false},
                {"ZXF", "装卸费", "01 销售费用", "0.00", false}
        };
        for (Object[] d : defs) {
            MstExpenseType e = new MstExpenseType();
            e.setTenantId(tenantId);
            e.setBookId(bookId);
            e.setExpenseCode((String) d[0]);
            e.setExpenseName((String) d[1]);
            e.setCategoryName((String) d[2]);
            e.setTaxRate(new BigDecimal((String) d[3]).setScale(2, RoundingMode.HALF_UP));
            boolean app = (Boolean) d[4];
            e.setIsApportion(app);
            e.setApportionMethod(app ? "BY_AMOUNT" : null);
            e.setNormalDeduct(false);
            e.setStatus("ENABLED");
            e.setVersion(0);
            e.setCreatedAt(now);
            e.setUpdatedAt(now);
            expenseTypeMapper.insert(e);
        }
    }

    // ==================== 项目 ====================
    public List<MstProject> listProjects(boolean includeDisabled, String categoryName, String keyword) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstProject> qw = new LambdaQueryWrapper<MstProject>()
                .eq(MstProject::getBookId, ctx.bookId());
        if (!includeDisabled) qw.eq(MstProject::getStatus, "ENABLED");
        if (categoryName != null && !categoryName.isBlank() && !"全部分类".equals(categoryName)) {
            qw.eq(MstProject::getCategoryName, categoryName);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(MstProject::getProjectCode, keyword).or().like(MstProject::getProjectName, keyword));
        }
        return projectMapper.selectList(qw.orderByAsc(MstProject::getId));
    }

    @Transactional
    public MstProject createProject(MstProject in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstProject p = new MstProject();
        p.setTenantId(ctx.tenantId());
        p.setBookId(ctx.bookId());
        p.setProjectCode(in.getProjectCode() != null && !in.getProjectCode().isBlank()
                ? in.getProjectCode().trim().toUpperCase()
                : codeGeneratorService.nextCode("MASTER", "PROJECT", LocalDate.now(ZoneOffset.UTC)));
        p.setProjectName(in.getProjectName().trim());
        p.setCategoryName(in.getCategoryName() == null || in.getCategoryName().isBlank() ? "00 未分类" : in.getCategoryName().trim());
        p.setManagerId(in.getManagerId());
        p.setDeptId(in.getDeptId());
        p.setPartnerId(in.getPartnerId());
        p.setStartDate(in.getStartDate());
        p.setEndDate(in.getEndDate());
        p.setBudgetAmount(in.getBudgetAmount() == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : in.getBudgetAmount().setScale(2, RoundingMode.HALF_UP));
        p.setProgressStatus(in.getProgressStatus() == null || in.getProgressStatus().isBlank() ? "IN_PROGRESS" : in.getProgressStatus().trim().toUpperCase());
        p.setRemark(trimOrNull(in.getRemark()));
        p.setExtJson(trimOrNull(in.getExtJson()));
        p.setStatus("ENABLED");
        p.setVersion(0);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        try {
            projectMapper.insert(p);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "项目编码已存在");
        }
        auditLogService.append("MASTER", "CREATE", "PROJECT", p.getId(), p.getProjectCode(), null, p);
        return p;
    }

    @Transactional
    public MstProject updateProject(Long id, MstProject in) {
        TenantContext ctx = TenantContextHolder.require();
        MstProject p = projectMapper.selectOne(new LambdaQueryWrapper<MstProject>()
                .eq(MstProject::getBookId, ctx.bookId()).eq(MstProject::getId, id));
        if (p == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "项目不存在");
        if (in.getProjectName() != null && !in.getProjectName().isBlank()) p.setProjectName(in.getProjectName().trim());
        if (in.getCategoryName() != null && !in.getCategoryName().isBlank()) p.setCategoryName(in.getCategoryName().trim());
        p.setManagerId(in.getManagerId());
        p.setDeptId(in.getDeptId());
        p.setPartnerId(in.getPartnerId());
        p.setStartDate(in.getStartDate());
        p.setEndDate(in.getEndDate());
        if (in.getBudgetAmount() != null) p.setBudgetAmount(in.getBudgetAmount().setScale(2, RoundingMode.HALF_UP));
        if (in.getProgressStatus() != null && !in.getProgressStatus().isBlank()) p.setProgressStatus(in.getProgressStatus().trim().toUpperCase());
        if (in.getRemark() != null) p.setRemark(trimOrNull(in.getRemark()));
        if (in.getExtJson() != null) p.setExtJson(trimOrNull(in.getExtJson()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) p.setStatus(normalizeStatus(in.getStatus()));
        p.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        projectMapper.updateById(p);
        return p;
    }

    // ==================== 地区 ====================
    public List<MstRegion> listRegions(String keyword) {
        TenantContext ctx = TenantContextHolder.require();
        seedRegions(ctx.tenantId(), ctx.bookId(), LocalDateTime.now(ZoneOffset.UTC));
        LambdaQueryWrapper<MstRegion> qw = new LambdaQueryWrapper<MstRegion>().eq(MstRegion::getBookId, ctx.bookId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(MstRegion::getRegionCode, keyword)
                    .or().like(MstRegion::getRegionName, keyword)
                    .or().like(MstRegion::getMnemonicCode, keyword));
        }
        return regionMapper.selectList(qw.orderByAsc(MstRegion::getSortOrder, MstRegion::getId));
    }

    @Transactional
    public MstRegion createRegion(MstRegion in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstRegion r = new MstRegion();
        r.setTenantId(ctx.tenantId());
        r.setBookId(ctx.bookId());
        r.setRegionCode(in.getRegionCode() != null && !in.getRegionCode().isBlank()
                ? in.getRegionCode().trim()
                : nextSimpleCode("DQ", regionMapper.selectCount(new LambdaQueryWrapper<MstRegion>().eq(MstRegion::getBookId, ctx.bookId()))));
        r.setRegionName(in.getRegionName().trim());
        r.setParentCode(in.getParentCode() == null || in.getParentCode().isBlank() ? "default" : in.getParentCode().trim());
        r.setRegionLevel(in.getRegionLevel() == null || in.getRegionLevel().isBlank() ? "PROVINCE" : in.getRegionLevel().trim().toUpperCase());
        r.setMnemonicCode(trimOrNull(in.getMnemonicCode()));
        r.setSortOrder(in.getSortOrder() == null ? 10 : in.getSortOrder());
        r.setRemark(trimOrNull(in.getRemark()));
        r.setIsPreset(false);
        r.setStatus("ENABLED");
        r.setVersion(0);
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        try {
            regionMapper.insert(r);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "地区编码已存在");
        }
        return r;
    }

    @Transactional
    public MstRegion updateRegion(Long id, MstRegion in) {
        TenantContext ctx = TenantContextHolder.require();
        MstRegion r = regionMapper.selectOne(new LambdaQueryWrapper<MstRegion>()
                .eq(MstRegion::getBookId, ctx.bookId()).eq(MstRegion::getId, id));
        if (r == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "地区不存在");
        if (in.getRegionName() != null && !in.getRegionName().isBlank()) r.setRegionName(in.getRegionName().trim());
        if (in.getParentCode() != null) r.setParentCode(trimOrNull(in.getParentCode()));
        if (in.getRegionLevel() != null && !in.getRegionLevel().isBlank()) r.setRegionLevel(in.getRegionLevel().trim().toUpperCase());
        if (in.getMnemonicCode() != null) r.setMnemonicCode(trimOrNull(in.getMnemonicCode()));
        if (in.getSortOrder() != null) r.setSortOrder(in.getSortOrder());
        if (in.getRemark() != null) r.setRemark(trimOrNull(in.getRemark()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) r.setStatus(normalizeStatus(in.getStatus()));
        r.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        regionMapper.updateById(r);
        return r;
    }

    // ==================== 品牌 ====================
    public List<MstBrand> listBrands(String keyword) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstBrand> qw = new LambdaQueryWrapper<MstBrand>().eq(MstBrand::getBookId, ctx.bookId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(MstBrand::getBrandCode, keyword)
                    .or().like(MstBrand::getBrandName, keyword)
                    .or().like(MstBrand::getEnglishName, keyword));
        }
        return brandMapper.selectList(qw.orderByAsc(MstBrand::getSortOrder, MstBrand::getId));
    }

    @Transactional
    public MstBrand createBrand(MstBrand in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstBrand b = new MstBrand();
        b.setTenantId(ctx.tenantId());
        b.setBookId(ctx.bookId());
        b.setBrandCode(in.getBrandCode() != null && !in.getBrandCode().isBlank()
                ? in.getBrandCode().trim().toUpperCase()
                : nextSimpleCode("PP", brandMapper.selectCount(new LambdaQueryWrapper<MstBrand>().eq(MstBrand::getBookId, ctx.bookId()))));
        b.setBrandName(in.getBrandName().trim());
        b.setEnglishName(trimOrNull(in.getEnglishName()));
        b.setSortOrder(in.getSortOrder() == null ? 10 : in.getSortOrder());
        b.setRemark(trimOrNull(in.getRemark()));
        b.setStatus("ENABLED");
        b.setVersion(0);
        b.setCreatedAt(now);
        b.setUpdatedAt(now);
        try {
            brandMapper.insert(b);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "品牌编码已存在");
        }
        return b;
    }

    @Transactional
    public MstBrand updateBrand(Long id, MstBrand in) {
        TenantContext ctx = TenantContextHolder.require();
        MstBrand b = brandMapper.selectOne(new LambdaQueryWrapper<MstBrand>()
                .eq(MstBrand::getBookId, ctx.bookId()).eq(MstBrand::getId, id));
        if (b == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "品牌不存在");
        if (in.getBrandName() != null && !in.getBrandName().isBlank()) b.setBrandName(in.getBrandName().trim());
        if (in.getEnglishName() != null) b.setEnglishName(trimOrNull(in.getEnglishName()));
        if (in.getSortOrder() != null) b.setSortOrder(in.getSortOrder());
        if (in.getRemark() != null) b.setRemark(trimOrNull(in.getRemark()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) b.setStatus(normalizeStatus(in.getStatus()));
        b.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        brandMapper.updateById(b);
        return b;
    }

    // ==================== 收入类型 ====================
    public List<MstIncomeType> listIncomeTypes(boolean includeDisabled, String categoryName, String keyword) {
        TenantContext ctx = TenantContextHolder.require();
        seedIncomeTypes(ctx.tenantId(), ctx.bookId(), LocalDateTime.now(ZoneOffset.UTC));
        LambdaQueryWrapper<MstIncomeType> qw = new LambdaQueryWrapper<MstIncomeType>().eq(MstIncomeType::getBookId, ctx.bookId());
        if (!includeDisabled) qw.eq(MstIncomeType::getStatus, "ENABLED");
        if (categoryName != null && !categoryName.isBlank() && !"全部分类".equals(categoryName)) {
            qw.eq(MstIncomeType::getCategoryName, categoryName);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(MstIncomeType::getIncomeCode, keyword).or().like(MstIncomeType::getIncomeName, keyword));
        }
        return incomeTypeMapper.selectList(qw.orderByAsc(MstIncomeType::getId));
    }

    @Transactional
    public MstIncomeType createIncomeType(MstIncomeType in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstIncomeType it = new MstIncomeType();
        it.setTenantId(ctx.tenantId());
        it.setBookId(ctx.bookId());
        it.setIncomeCode(in.getIncomeCode() != null && !in.getIncomeCode().isBlank()
                ? in.getIncomeCode().trim().toUpperCase()
                : nextSimpleCode("SR", incomeTypeMapper.selectCount(new LambdaQueryWrapper<MstIncomeType>().eq(MstIncomeType::getBookId, ctx.bookId()))));
        it.setIncomeName(in.getIncomeName().trim());
        it.setCategoryName(in.getCategoryName() == null || in.getCategoryName().isBlank() ? "00 未分类" : in.getCategoryName().trim());
        it.setTaxRate(in.getTaxRate() == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : in.getTaxRate().setScale(2, RoundingMode.HALF_UP));
        it.setSubjectCode(trimOrNull(in.getSubjectCode()));
        it.setRemark(trimOrNull(in.getRemark()));
        it.setStatus("ENABLED");
        it.setVersion(0);
        it.setCreatedAt(now);
        it.setUpdatedAt(now);
        try {
            incomeTypeMapper.insert(it);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "收入编码已存在");
        }
        return it;
    }

    @Transactional
    public MstIncomeType updateIncomeType(Long id, MstIncomeType in) {
        TenantContext ctx = TenantContextHolder.require();
        MstIncomeType it = incomeTypeMapper.selectOne(new LambdaQueryWrapper<MstIncomeType>()
                .eq(MstIncomeType::getBookId, ctx.bookId()).eq(MstIncomeType::getId, id));
        if (it == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "收入类型不存在");
        if (in.getIncomeName() != null && !in.getIncomeName().isBlank()) it.setIncomeName(in.getIncomeName().trim());
        if (in.getCategoryName() != null && !in.getCategoryName().isBlank()) it.setCategoryName(in.getCategoryName().trim());
        if (in.getTaxRate() != null) it.setTaxRate(in.getTaxRate().setScale(2, RoundingMode.HALF_UP));
        if (in.getSubjectCode() != null) it.setSubjectCode(trimOrNull(in.getSubjectCode()));
        if (in.getRemark() != null) it.setRemark(trimOrNull(in.getRemark()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) it.setStatus(normalizeStatus(in.getStatus()));
        it.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        incomeTypeMapper.updateById(it);
        return it;
    }

    // ==================== 费用类型 ====================
    public List<MstExpenseType> listExpenseTypes(boolean includeDisabled, String categoryName, String keyword) {
        TenantContext ctx = TenantContextHolder.require();
        seedExpenseTypes(ctx.tenantId(), ctx.bookId(), LocalDateTime.now(ZoneOffset.UTC));
        LambdaQueryWrapper<MstExpenseType> qw = new LambdaQueryWrapper<MstExpenseType>().eq(MstExpenseType::getBookId, ctx.bookId());
        if (!includeDisabled) qw.eq(MstExpenseType::getStatus, "ENABLED");
        if (categoryName != null && !categoryName.isBlank() && !"全部分类".equals(categoryName)) {
            qw.eq(MstExpenseType::getCategoryName, categoryName);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(MstExpenseType::getExpenseCode, keyword).or().like(MstExpenseType::getExpenseName, keyword));
        }
        return expenseTypeMapper.selectList(qw.orderByAsc(MstExpenseType::getId));
    }

    @Transactional
    public MstExpenseType createExpenseType(MstExpenseType in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstExpenseType e = new MstExpenseType();
        e.setTenantId(ctx.tenantId());
        e.setBookId(ctx.bookId());
        e.setExpenseCode(in.getExpenseCode() != null && !in.getExpenseCode().isBlank()
                ? in.getExpenseCode().trim().toUpperCase()
                : nextSimpleCode("FY", expenseTypeMapper.selectCount(new LambdaQueryWrapper<MstExpenseType>().eq(MstExpenseType::getBookId, ctx.bookId()))));
        e.setExpenseName(in.getExpenseName().trim());
        e.setCategoryName(in.getCategoryName() == null || in.getCategoryName().isBlank() ? "00 未分类" : in.getCategoryName().trim());
        e.setTaxRate(in.getTaxRate() == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : in.getTaxRate().setScale(2, RoundingMode.HALF_UP));
        e.setIsApportion(Boolean.TRUE.equals(in.getIsApportion()));
        e.setApportionMethod(Boolean.TRUE.equals(in.getIsApportion()) ? (in.getApportionMethod() == null ? "BY_AMOUNT" : in.getApportionMethod()) : null);
        e.setNormalDeduct(Boolean.TRUE.equals(in.getNormalDeduct()));
        e.setSubjectCode(trimOrNull(in.getSubjectCode()));
        e.setDefaultDeptId(in.getDefaultDeptId());
        e.setRemark(trimOrNull(in.getRemark()));
        e.setStatus("ENABLED");
        e.setVersion(0);
        e.setCreatedAt(now);
        e.setUpdatedAt(now);
        try {
            expenseTypeMapper.insert(e);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "费用编码已存在");
        }
        return e;
    }

    @Transactional
    public MstExpenseType updateExpenseType(Long id, MstExpenseType in) {
        TenantContext ctx = TenantContextHolder.require();
        MstExpenseType e = expenseTypeMapper.selectOne(new LambdaQueryWrapper<MstExpenseType>()
                .eq(MstExpenseType::getBookId, ctx.bookId()).eq(MstExpenseType::getId, id));
        if (e == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "费用类型不存在");
        if (in.getExpenseName() != null && !in.getExpenseName().isBlank()) e.setExpenseName(in.getExpenseName().trim());
        if (in.getCategoryName() != null && !in.getCategoryName().isBlank()) e.setCategoryName(in.getCategoryName().trim());
        if (in.getTaxRate() != null) e.setTaxRate(in.getTaxRate().setScale(2, RoundingMode.HALF_UP));
        if (in.getIsApportion() != null) e.setIsApportion(in.getIsApportion());
        e.setApportionMethod(Boolean.TRUE.equals(e.getIsApportion()) ? in.getApportionMethod() : null);
        if (in.getNormalDeduct() != null) e.setNormalDeduct(in.getNormalDeduct());
        if (in.getSubjectCode() != null) e.setSubjectCode(trimOrNull(in.getSubjectCode()));
        e.setDefaultDeptId(in.getDefaultDeptId());
        if (in.getRemark() != null) e.setRemark(trimOrNull(in.getRemark()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) e.setStatus(normalizeStatus(in.getStatus()));
        e.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        expenseTypeMapper.updateById(e);
        return e;
    }

    // ==================== 往来单位商品编码 ====================
    public List<MstPartnerSkuCode> listPartnerSkuCodes(String mode) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstPartnerSkuCode> qw = new LambdaQueryWrapper<MstPartnerSkuCode>()
                .eq(MstPartnerSkuCode::getBookId, ctx.bookId());
        if (mode != null && !mode.isBlank()) qw.eq(MstPartnerSkuCode::getMappingMode, mode.toUpperCase());
        return partnerSkuCodeMapper.selectList(qw.orderByDesc(MstPartnerSkuCode::getId));
    }

    @Transactional
    public MstPartnerSkuCode savePartnerSkuCode(MstPartnerSkuCode in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstPartnerSkuCode m = new MstPartnerSkuCode();
        m.setTenantId(ctx.tenantId());
        m.setBookId(ctx.bookId());
        m.setMappingMode(in.getMappingMode() == null ? "PARTNER" : in.getMappingMode().toUpperCase());
        m.setPartnerId(in.getPartnerId());
        m.setPartnerCatName(trimOrNull(in.getPartnerCatName()));
        m.setSkuId(in.getSkuId());
        m.setUnitName(in.getUnitName() == null || in.getUnitName().isBlank() ? "-" : in.getUnitName().trim());
        m.setPartnerSkuCode(in.getPartnerSkuCode().trim());
        m.setPartnerSkuName(trimOrNull(in.getPartnerSkuName()));
        m.setPartnerSkuSpec(trimOrNull(in.getPartnerSkuSpec()));
        m.setPartnerBarcode(trimOrNull(in.getPartnerBarcode()));
        m.setAgreedPrice(in.getAgreedPrice());
        m.setRemark(trimOrNull(in.getRemark()));
        m.setCreatedAt(now);
        m.setUpdatedAt(now);
        partnerSkuCodeMapper.insert(m);
        return m;
    }

    @Transactional
    public MstPartnerSkuCode updatePartnerSkuCode(Long id, MstPartnerSkuCode in) {
        TenantContext ctx = TenantContextHolder.require();
        MstPartnerSkuCode m = partnerSkuCodeMapper.selectOne(new LambdaQueryWrapper<MstPartnerSkuCode>()
                .eq(MstPartnerSkuCode::getBookId, ctx.bookId()).eq(MstPartnerSkuCode::getId, id));
        if (m == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "映射记录不存在");
        if (in.getMappingMode() != null && !in.getMappingMode().isBlank()) m.setMappingMode(in.getMappingMode().toUpperCase());
        m.setPartnerId(in.getPartnerId());
        if (in.getPartnerCatName() != null) m.setPartnerCatName(trimOrNull(in.getPartnerCatName()));
        if (in.getSkuId() != null) m.setSkuId(in.getSkuId());
        if (in.getUnitName() != null && !in.getUnitName().isBlank()) m.setUnitName(in.getUnitName().trim());
        if (in.getPartnerSkuCode() != null && !in.getPartnerSkuCode().isBlank()) m.setPartnerSkuCode(in.getPartnerSkuCode().trim());
        if (in.getPartnerSkuName() != null) m.setPartnerSkuName(trimOrNull(in.getPartnerSkuName()));
        if (in.getPartnerSkuSpec() != null) m.setPartnerSkuSpec(trimOrNull(in.getPartnerSkuSpec()));
        if (in.getPartnerBarcode() != null) m.setPartnerBarcode(trimOrNull(in.getPartnerBarcode()));
        m.setAgreedPrice(in.getAgreedPrice());
        if (in.getRemark() != null) m.setRemark(trimOrNull(in.getRemark()));
        m.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        partnerSkuCodeMapper.updateById(m);
        return m;
    }

    @Transactional
    public void deletePartnerSkuCode(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        partnerSkuCodeMapper.delete(new LambdaQueryWrapper<MstPartnerSkuCode>()
                .eq(MstPartnerSkuCode::getBookId, ctx.bookId())
                .eq(MstPartnerSkuCode::getId, id));
    }

    // ==================== 物流快递网点 ====================
    public List<MstLogisticsBranch> listLogisticsBranches(String keyword) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<MstLogisticsBranch> qw = new LambdaQueryWrapper<MstLogisticsBranch>()
                .eq(MstLogisticsBranch::getBookId, ctx.bookId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(MstLogisticsBranch::getBranchName, keyword)
                    .or().like(MstLogisticsBranch::getBranchCode, keyword)
                    .or().like(MstLogisticsBranch::getCompanyName, keyword)
                    .or().like(MstLogisticsBranch::getCompanyCode, keyword));
        }
        return logisticsBranchMapper.selectList(qw.orderByDesc(MstLogisticsBranch::getId));
    }

    @Transactional
    public MstLogisticsBranch createLogisticsBranch(MstLogisticsBranch in) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MstLogisticsBranch b = new MstLogisticsBranch();
        b.setTenantId(ctx.tenantId());
        b.setBookId(ctx.bookId());
        b.setWaybillType(in.getWaybillType() == null || in.getWaybillType().isBlank() ? "菜鸟电子面单" : in.getWaybillType());
        b.setTemplateName(trimOrNull(in.getTemplateName()));
        b.setBranchName(in.getBranchName().trim());
        b.setBranchCode(trimOrNull(in.getBranchCode()));
        b.setCompanyName(in.getCompanyName().trim());
        b.setCompanyCode(in.getCompanyCode() == null || in.getCompanyCode().isBlank() ? "OTHER" : in.getCompanyCode().trim().toUpperCase());
        b.setMonthlyAccount(trimOrNull(in.getMonthlyAccount()));
        b.setContactName(trimOrNull(in.getContactName()));
        b.setContactMobile(trimOrNull(in.getContactMobile()));
        b.setAddress(trimOrNull(in.getAddress()));
        b.setPartnerName(trimOrNull(in.getPartnerName()));
        b.setIsDefault(Boolean.TRUE.equals(in.getIsDefault()));
        b.setRemark(trimOrNull(in.getRemark()));
        b.setStatus("ENABLED");
        b.setVersion(0);
        b.setCreatedAt(now);
        b.setUpdatedAt(now);
        logisticsBranchMapper.insert(b);
        return b;
    }

    @Transactional
    public MstLogisticsBranch updateLogisticsBranch(Long id, MstLogisticsBranch in) {
        TenantContext ctx = TenantContextHolder.require();
        MstLogisticsBranch b = logisticsBranchMapper.selectOne(new LambdaQueryWrapper<MstLogisticsBranch>()
                .eq(MstLogisticsBranch::getBookId, ctx.bookId()).eq(MstLogisticsBranch::getId, id));
        if (b == null) throw new BizException(ErrorCode.ERR_NOT_FOUND, "快递网点不存在");
        if (in.getWaybillType() != null && !in.getWaybillType().isBlank()) b.setWaybillType(in.getWaybillType());
        if (in.getTemplateName() != null) b.setTemplateName(trimOrNull(in.getTemplateName()));
        if (in.getBranchName() != null && !in.getBranchName().isBlank()) b.setBranchName(in.getBranchName().trim());
        if (in.getBranchCode() != null) b.setBranchCode(trimOrNull(in.getBranchCode()));
        if (in.getCompanyName() != null && !in.getCompanyName().isBlank()) b.setCompanyName(in.getCompanyName().trim());
        if (in.getCompanyCode() != null && !in.getCompanyCode().isBlank()) b.setCompanyCode(in.getCompanyCode().trim().toUpperCase());
        if (in.getMonthlyAccount() != null) b.setMonthlyAccount(trimOrNull(in.getMonthlyAccount()));
        if (in.getContactName() != null) b.setContactName(trimOrNull(in.getContactName()));
        if (in.getContactMobile() != null) b.setContactMobile(trimOrNull(in.getContactMobile()));
        if (in.getAddress() != null) b.setAddress(trimOrNull(in.getAddress()));
        if (in.getPartnerName() != null) b.setPartnerName(trimOrNull(in.getPartnerName()));
        if (in.getIsDefault() != null) b.setIsDefault(in.getIsDefault());
        if (in.getRemark() != null) b.setRemark(trimOrNull(in.getRemark()));
        if (in.getStatus() != null && !in.getStatus().isBlank()) b.setStatus(normalizeStatus(in.getStatus()));
        b.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        logisticsBranchMapper.updateById(b);
        return b;
    }

    @Transactional
    public void deleteLogisticsBranch(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        logisticsBranchMapper.delete(new LambdaQueryWrapper<MstLogisticsBranch>()
                .eq(MstLogisticsBranch::getBookId, ctx.bookId())
                .eq(MstLogisticsBranch::getId, id));
    }

    private String normalizeStatus(String status) {
        String s = status.trim().toUpperCase();
        return "ACTIVE".equals(s) ? "ENABLED" : s;
    }

    private String nextSimpleCode(String prefix, Long count) {
        long seq = (count == null ? 0L : count) + 1L;
        return prefix + String.format("%03d", seq);
    }

    private String trimOrNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
