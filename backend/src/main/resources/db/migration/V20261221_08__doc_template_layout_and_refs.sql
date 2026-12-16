-- 单据模板设置：布局调整、关联引用字段（+）、字段说明与全模块模板字段扩展
ALTER TABLE sys_doc_template
    ADD COLUMN layout_config_json TEXT NULL COMMENT '布局配置JSON(表头列数/表尾列数/表格密度)' AFTER memory_config_json;

ALTER TABLE sys_doc_template_field
    ADD COLUMN col_span INT NOT NULL DEFAULT 1 COMMENT '表单区所占栏数(1-4)' AFTER col_width,
    ADD COLUMN fixed_pos VARCHAR(16) NULL COMMENT '表体列固定位置(LEFT/RIGHT/NONE)' AFTER col_span,
    ADD COLUMN ref_source VARCHAR(64) NULL COMMENT '可展开引用属性的主数据对象(DEPT/EMP/PARTNER/WAREHOUSE/SKU/PROJECT/ACCOUNT)' AFTER enum_type_code,
    ADD COLUMN parent_field_key VARCHAR(64) NULL COMMENT '由关联(+)展开时的父字段key' AFTER ref_source,
    ADD COLUMN help_tip VARCHAR(255) NULL COMMENT '字段旁问号提示文案' AFTER parent_field_key;
