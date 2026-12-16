-- V20261221_09: 打印模板管理表 + 档案自定义项元数据增强 + 仓库/项目档案 ext_json 扩展

CREATE TABLE sys_print_template (
    id              BIGINT        NOT NULL COMMENT '打印模板ID(雪花)',
    tenant_id       BIGINT        NOT NULL COMMENT '租户ID',
    book_id         BIGINT        NOT NULL COMMENT '账套ID',
    doc_type        VARCHAR(32)   NOT NULL COMMENT '单据类型编码(如 PR/PO/SO/INV_OTHER_IN)',
    template_name   VARCHAR(64)   NOT NULL COMMENT '打印模板名称',
    paper_type      VARCHAR(24)   NOT NULL DEFAULT 'A4' COMMENT 'A4/A5/HALF_A4/THIRD_A4/RECEIPT_80/CUSTOM',
    orientation     VARCHAR(16)   NOT NULL DEFAULT 'PORTRAIT' COMMENT 'PORTRAIT=纵向, LANDSCAPE=横向',
    paper_width_mm  DECIMAL(8,2)  NOT NULL DEFAULT 210.00 COMMENT '纸张宽度(mm)',
    paper_height_mm DECIMAL(8,2)  NOT NULL DEFAULT 297.00 COMMENT '纸张高度(mm)',
    margin_top_mm   DECIMAL(6,2)  NOT NULL DEFAULT 10.00 COMMENT '上边距(mm)',
    margin_bottom_mm DECIMAL(6,2) NOT NULL DEFAULT 10.00 COMMENT '下边距(mm)',
    margin_left_mm  DECIMAL(6,2)  NOT NULL DEFAULT 10.00 COMMENT '左边距(mm)',
    margin_right_mm DECIMAL(6,2)  NOT NULL DEFAULT 10.00 COMMENT '右边距(mm)',
    is_default      TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否该单据默认打印模板(1=默认)',
    is_system       TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否系统预置模板',
    design_json     LONGTEXT      NOT NULL COMMENT '打印排版JSON(标题/表头字段/表体列/页脚签字/水印)',
    version         INT           NOT NULL DEFAULT 1 COMMENT '模板版本号',
    created_by      BIGINT        NULL,
    created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT        NULL,
    updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_print_tpl_doc (tenant_id, book_id, doc_type, is_default)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='单据打印模板配置';

ALTER TABLE sys_custom_field
    ADD COLUMN default_value VARCHAR(255) NULL COMMENT '默认值(日期支持{TODAY})' AFTER enum_type_code,
    ADD COLUMN show_in_list  TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否在档案列表展示(1=是)' AFTER required,
    ADD COLUMN searchable    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否参与关键词/筛选查询(1=是)' AFTER show_in_list,
    ADD COLUMN placeholder   VARCHAR(128) NULL COMMENT '输入提示文案' AFTER searchable,
    ADD COLUMN updated_by    BIGINT       NULL AFTER created_at,
    ADD COLUMN updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) AFTER updated_by;

ALTER TABLE mst_warehouse
    ADD COLUMN ext_json JSON NULL COMMENT '档案自定义项扩展数据' AFTER vehicle_remark;

ALTER TABLE mst_project
    ADD COLUMN ext_json JSON NULL COMMENT '档案自定义项扩展数据' AFTER remark;
