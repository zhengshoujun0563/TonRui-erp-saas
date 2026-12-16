package com.shengyitong.erp.common.api;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    OK(HttpStatus.OK, "success"),
    AUTH_UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "未登录或会话已失效"),
    AUTH_FORBIDDEN(HttpStatus.FORBIDDEN, "无权限访问该资源"),
    AUTH_ACCOUNT_LOCKED(HttpStatus.UNPROCESSABLE_ENTITY, "账号已锁定，请稍后再试"),
    AUTH_LOGIN_TIME_DENIED(HttpStatus.UNPROCESSABLE_ENTITY, "当前不在允许的登录时间窗口内"),
    ERR_NOT_FOUND(HttpStatus.NOT_FOUND, "资源不存在"),
    ERR_BAD_REQUEST(HttpStatus.BAD_REQUEST, "请求参数不合法"),
    ERR_IDEMPOTENCY_CONFLICT(HttpStatus.CONFLICT, "重复提交或幂等请求正在处理中"),
    ERR_OPTIMISTIC_LOCK(HttpStatus.CONFLICT, "数据已被他人修改，请刷新后重试"),
    ERR_UNIQUE_CONFLICT(HttpStatus.CONFLICT, "编码或唯一标识已存在"),
    ERR_PERIOD_LOCKED(HttpStatus.UNPROCESSABLE_ENTITY, "业务日期处于已锁账期间，禁止新增或修改"),
    ERR_BOOK_ALREADY_ENABLED(HttpStatus.UNPROCESSABLE_ENTITY, "账套已正式启用，禁止直接修改期初"),
    ERR_OPTION_LOCKED_AFTER_INIT(HttpStatus.UNPROCESSABLE_ENTITY, "账套启用后该选项已冻结"),
    ERR_PENDING_AUDIT_EXISTS(HttpStatus.UNPROCESSABLE_ENTITY, "存在待审核单据，禁止关闭审核开关"),
    ERR_CORE_FIELD_PROTECTED(HttpStatus.UNPROCESSABLE_ENTITY, "核心字段不可隐藏或取消必填"),
    ERR_LAST_OWNER_PROTECTED(HttpStatus.UNPROCESSABLE_ENTITY, "禁止撤销企业最后一个老板角色"),
    ERR_IMMUTABLE_ROLE(HttpStatus.UNPROCESSABLE_ENTITY, "预置老板角色不可修改"),
    ERR_OVER_RECEIPT(HttpStatus.UNPROCESSABLE_ENTITY, "入库数量超过采购订单允许上限"),
    ERR_OVER_DELIVERY(HttpStatus.UNPROCESSABLE_ENTITY, "出库数量超过销售订单允许上限"),
    ERR_NEGATIVE_STOCK(HttpStatus.UNPROCESSABLE_ENTITY, "库存现存量不足，严禁负库存"),
    ERR_OVER_WRITEOFF(HttpStatus.UNPROCESSABLE_ENTITY, "核销金额超过未核销余额"),
    ERR_POSTED_DOC_DELETE_FORBIDDEN(HttpStatus.UNPROCESSABLE_ENTITY, "已生效单据严禁删除或移入回收站"),
    ERR_DOC_HAS_DOWNSTREAM(HttpStatus.UNPROCESSABLE_ENTITY, "单据存在下游引用，禁止反审核"),
    ERR_DOC_HAS_WRITEOFF(HttpStatus.UNPROCESSABLE_ENTITY, "单据已存在往来核销，禁止反审核"),
    ERR_UNPOST_CAUSES_NEGATIVE_STOCK(HttpStatus.UNPROCESSABLE_ENTITY, "反审核将导致库存现存量为负，已拦截"),
    ERR_UNPOST_SUBSEQUENT_OUTBOUND(HttpStatus.UNPROCESSABLE_ENTITY, "该入库单之后已发生后续出库，禁止直接反审核"),
    ERR_DOC_PARTIAL_PERM_READONLY(HttpStatus.UNPROCESSABLE_ENTITY, "当前为部分明细授权只读视图，禁止编辑或反审核"),
    ERR_INTERNAL(HttpStatus.INTERNAL_SERVER_ERROR, "系统内部异常");

    private final HttpStatus httpStatus;
    private final String defaultMessage;

    ErrorCode(HttpStatus httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
