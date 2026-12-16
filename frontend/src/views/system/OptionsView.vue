<template>
  <div class="hsy-page options-page" v-loading="loading">
    <!-- 顶部标题与下划线搜索框（1:1 复刻好生意选项设置顶栏） -->
    <div class="hsy-page-header">
      <div class="hsy-page-title">
        <span>选项设置</span>
      </div>
      <div class="opt-search-wrap">
        <el-input
          v-model="searchKeyword"
          clearable
          size="small"
          placeholder="搜索选项名称或说明"
          style="width: 280px"
        />
      </div>
      <div class="opt-help-links">
        <el-tag size="small" type="info" effect="plain">共 {{ optionList.length }} 项账套配置</el-tag>
      </div>
    </div>

    <div class="opt-body">
      <!-- 左侧 156px 竖向 7 大分组页签 -->
      <aside class="opt-left-tabs">
        <button
          v-for="g in GROUPS"
          :key="g.code"
          type="button"
          class="opt-tab-btn"
          :class="{ active: activeGroup === g.code }"
          @click="activeGroup = g.code"
        >
          <span>{{ g.label }}</span>
        </button>
      </aside>

      <!-- 右侧选项内容区 -->
      <section class="opt-content">
        <div class="hsy-tip-banner" style="margin: 0 0 14px">
          <span>ℹ</span>
          <span v-if="activeGroup === 'MARKETING'">设置成功后，将会在第二天生效。</span>
          <span v-else>设置成功后，须按 "F5" 键刷新页面或重新登录才会生效。带锁标识的选项在启用账套后不可修改。</span>
        </div>

        <!-- ========== 1. 营销设置 ========== -->
        <div v-if="activeGroup === 'MARKETING'" class="opt-group-wrap">
          <div class="opt-item" v-show="matchSearch('新品标准 生命周期')">
            <div class="opt-q">企业经营一款新的商品，都会对新品有一套独立的考核机制，需要定义新品的生命周期。(随时可修改)</div>
            <div class="opt-row">
              <span>新品标准</span>
              <el-input-number v-model="numVals.new_sku_days" :min="1" :max="365" size="small" @change="setOpt('new_sku_days', String(numVals.new_sku_days))" />
              <span>天</span>
              <span class="opt-note">（新建商品在 {{ numVals.new_sku_days }} 天范围内，系统会给商品打上【新品】标签）</span>
            </div>
          </div>

          <div class="opt-item" v-show="matchSearch('滞销标准 滞销产品')">
            <div class="opt-q">在企业经营过程中，商品若长时间没有任何销售时，就可能成为滞销产品。(随时可修改)</div>
            <div class="opt-row">
              <span>滞销标准</span>
              <el-input-number v-model="numVals.slow_moving_days" :min="1" :max="999" size="small" @change="setOpt('slow_moving_days', String(numVals.slow_moving_days))" />
              <span>天</span>
              <span class="opt-note">（当商品 {{ numVals.slow_moving_days }} 天没有发生交易，系统会自动给商品打上【滞销】标签）</span>
            </div>
          </div>

          <div class="opt-item" v-show="matchSearch('睡眠客户标准')">
            <div class="opt-q">如果客户长时间内没有与企业发生任何交易时，那么这个客户就有流失的可能性，这时应该及时招回客户。(随时可修改)</div>
            <div class="opt-row">
              <span>睡眠客户标准</span>
              <el-input-number v-model="numVals.sleep_customer_days" :min="1" :max="999" size="small" @change="setOpt('sleep_customer_days', String(numVals.sleep_customer_days))" />
              <span>天</span>
              <span class="opt-note">（当客户 {{ numVals.sleep_customer_days }} 天没有发生交易，系统会自动给客户打上【睡眠】标签）</span>
            </div>
          </div>

          <div class="opt-item" v-show="matchSearch('流失客户标准')">
            <div class="opt-q">如果客户很长时间没有与企业发生任何交易，那么这个客户很可能已经流失。(随时可修改)</div>
            <div class="opt-row">
              <span>流失客户标准</span>
              <el-input-number v-model="numVals.lost_customer_days" :min="1" :max="999" size="small" @change="setOpt('lost_customer_days', String(numVals.lost_customer_days))" />
              <span>天</span>
              <span class="opt-note">（当客户 {{ numVals.lost_customer_days }} 天没有发生交易，系统会自动给客户打上【流失】标签）</span>
            </div>
          </div>
        </div>

        <!-- ========== 2. 采购设置 ========== -->
        <div v-else-if="activeGroup === 'PURCHASE'" class="opt-group-wrap">
          <div v-for="item in PURCHASE_RADIO_ITEMS" :key="item.key" class="opt-item" v-show="matchSearch(item.title + ' ' + (item.desc || ''))">
            <div class="opt-q">
              {{ item.title }}
              <el-tag v-if="isLocked(item.key)" size="small" type="warning" effect="plain">已冻结</el-tag>
            </div>
            <div v-if="item.desc" class="opt-sub">{{ item.desc }}</div>
            <el-radio-group v-model="draft[item.key]" :disabled="isLocked(item.key)">
              <el-radio v-for="op in item.options" :key="op.value" :value="op.value">{{ op.label }}</el-radio>
            </el-radio-group>
          </div>
        </div>

        <!-- ========== 3. 销售设置 ========== -->
        <div v-else-if="activeGroup === 'SALES'" class="opt-group-wrap">
          <div v-for="item in SALES_RADIO_ITEMS" :key="item.key" class="opt-item" v-show="matchSearch(item.title + ' ' + (item.desc || ''))">
            <div class="opt-q">
              {{ item.title }}
              <el-tag v-if="isLocked(item.key)" size="small" type="warning" effect="plain">启用后冻结</el-tag>
            </div>
            <div v-if="item.desc" class="opt-sub">{{ item.desc }}</div>
            <el-radio-group v-model="draft[item.key]" :disabled="isLocked(item.key)">
              <el-radio v-for="op in item.options" :key="op.value" :value="op.value">{{ op.label }}</el-radio>
            </el-radio-group>
          </div>

          <div class="opt-item" v-show="matchSearch('默认下单数量 扫码')">
            <div class="opt-q">销售填单/扫码，默认下单数量设置(随时可修改)</div>
            <div class="opt-sub">注：此功能影响【电脑端】销售订单、销货单，开启后录入商品会自动带入数量。</div>
            <div class="opt-row">
              <span>销售开单，默认下单数量</span>
              <el-input v-model="draft.sal_default_order_qty" size="small" placeholder="为空则默认不带入" style="width: 140px" />
            </div>
          </div>
        </div>

        <!-- ========== 4. 库存设置 ========== -->
        <div v-else-if="activeGroup === 'INVENTORY'" class="opt-group-wrap">
          <div class="opt-item" v-show="matchSearch('浮动计量 换算关系')">
            <div class="opt-q">您经营的商品中，多个计量单位之间的换算关系存在不固定的情况吗？</div>
            <div class="opt-sub">比如钢材/生鲜行业中，箱与斤、根与吨之间的换算关系不固定。</div>
            <el-checkbox v-model="boolVals.float_unit_conversion" @change="setOpt('float_unit_conversion', String(boolVals.float_unit_conversion))">
              存在计量单位之间的换算关系不固定（可随时修改，关闭后不影响已启用浮动计量的商品）
            </el-checkbox>
          </div>

          <div class="opt-item" v-show="matchSearch('库存安全预警 维度 商品 仓库')">
            <div class="opt-q">您需要按哪些维度做库存安全预警？(随时可修改，修改后将删除已设置的预警线)</div>
            <el-checkbox-group v-model="multiVals.stock_warn_dims" @change="syncCsv('stock_warn_dims')">
              <el-checkbox value="SKU">商品</el-checkbox>
              <el-checkbox value="WAREHOUSE">仓库</el-checkbox>
            </el-checkbox-group>
          </div>

          <div class="opt-item" v-show="matchSearch('库存管控 现存量 负库存 可用量')">
            <div class="opt-q">您如何进行库存管控呢？(随时可修改)</div>
            <div class="opt-sub-block">
              <div class="sub-k">按 "现存量" 管控 <el-tag size="small" type="danger" effect="plain">严禁负库存红线</el-tag></div>
              <el-radio-group v-model="draft.allow_negative_stock" :disabled="isLocked('allow_negative_stock')">
                <el-radio value="true">不管控（允许负库存）</el-radio>
                <el-radio value="false">严格管控（禁止负库存，现存量不足无法出库）</el-radio>
              </el-radio-group>
            </div>
            <div class="opt-sub-block">
              <div class="sub-k">按 "可用量" 管控</div>
              <el-radio-group v-model="draft.available_qty_control">
                <el-radio value="NONE">不需要管控</el-radio>
                <el-radio value="WARN">仅提示</el-radio>
                <el-radio value="BLOCK">严格管控，可用量不足时，无法保存</el-radio>
              </el-radio-group>
            </div>
          </div>

          <div class="opt-item" v-show="matchSearch('可用量计算公式 预计入库量 预计出库量')">
            <div class="opt-q">可用量计算公式（调整公式因子后，系统会重新计算所有商品的可用量）</div>
            <div class="formula-box">可用量 = 现存量 + 预计入库量 - 预计出库量</div>
            <div class="opt-sub-block">
              <div class="sub-k">预计入库量：</div>
              <el-checkbox-group v-model="multiVals.avail_in_factors" @change="syncCsv('avail_in_factors')">
                <el-checkbox value="PO_IN_TRANSIT">采购在途量</el-checkbox>
                <el-checkbox value="PUR_WAIT_IN">进货待入量</el-checkbox>
                <el-checkbox value="PROD_WAIT_IN">产品待入量</el-checkbox>
                <el-checkbox value="OTHER_IN_TRANSIT">其他在途量</el-checkbox>
                <el-checkbox value="TRANSFER_IN_TRANSIT">调拨在途量</el-checkbox>
                <el-checkbox value="REQ_IN_TRANSIT">要货在途量</el-checkbox>
              </el-checkbox-group>
            </div>
            <div class="opt-sub-block">
              <div class="sub-k">预计出库量：</div>
              <el-checkbox-group v-model="multiVals.avail_out_factors" @change="syncCsv('avail_out_factors')">
                <el-checkbox value="SO_LOCKED">订单占用量</el-checkbox>
                <el-checkbox value="SAL_WAIT_OUT">销货待发量</el-checkbox>
                <el-checkbox value="MAT_WAIT_OUT">材料待发量</el-checkbox>
                <el-checkbox value="OTHER_WAIT_OUT">其他待发量</el-checkbox>
                <el-checkbox value="TRANSFER_WAIT_OUT">调拨待发量</el-checkbox>
                <el-checkbox value="REQ_WAIT_OUT">要货待发量</el-checkbox>
              </el-checkbox-group>
            </div>
          </div>

          <div class="opt-item" v-show="matchSearch('确认销售出库 扣减现存量')">
            <div class="opt-q">您在哪个环节确认销售出库？(随时可修改)</div>
            <el-radio-group v-model="draft.sal_stock_out_stage" class="col-radios">
              <el-radio value="ON_DELIVERY_AUDIT">业务员录入并审核销货单后，即可确认出库并扣减现存量。</el-radio>
              <el-radio value="ON_WH_CONFIRM">仓库完成发货出库后，由仓管员确认后再扣减现存量。</el-radio>
            </el-radio-group>
          </div>

          <div class="opt-item" v-show="matchSearch('成本维度 成本核算方式 移动平均 先进先出 全月平均')">
            <div class="opt-q">
              您计算商品成本时，考虑以下哪些因素？(填了单据/启用账套后不可以更改)
              <el-tag v-if="isLocked('costing_dimension')" size="small" type="warning" effect="plain">已冻结</el-tag>
            </div>
            <el-radio-group v-model="draft.costing_dimension" :disabled="isLocked('costing_dimension')">
              <el-radio value="SKU">商品</el-radio>
              <el-radio value="WAREHOUSE_SKU">商品 + 仓库（按仓独立核算）</el-radio>
            </el-radio-group>

            <div class="opt-q" style="margin-top: 14px">
              在商品成本计算时，您需要启用哪种成本核算方式？
              <el-tag v-if="isLocked('costing_method')" size="small" type="warning" effect="plain">已冻结</el-tag>
            </div>
            <el-radio-group v-model="draft.costing_method" :disabled="isLocked('costing_method')" class="col-radios">
              <el-radio value="MOVING_AVG">移动平均（适合绝大部分成本核算场景，能够准确反映当前商品的成本及利润）</el-radio>
              <el-radio value="FIFO">先进先出（只影响出库成本取值方式，不解决实物出库顺序）</el-radio>
              <el-radio value="MONTH_AVG">全月平均（同一期间内的出库成本和月末结存相同，修正价格波动）</el-radio>
            </el-radio-group>
          </div>

          <div class="opt-item" v-show="matchSearch('零成本 成本取价 手工确定出库成本 现存量报表快速调整')">
            <div class="opt-q">业务单据中是否对零成本的商品进行提示？(随时可修改)</div>
            <el-radio-group v-model="draft.zero_cost_prompt">
              <el-radio value="false">不需要提示</el-radio>
              <el-radio value="true">需要提示</el-radio>
            </el-radio-group>

            <div class="opt-q" style="margin-top: 14px">您如何进行成本取价呢？(随时可修改)</div>
            <div class="opt-sub-block">
              <div class="sub-k">入库成本取价：</div>
              <el-radio-group v-model="draft.inbound_cost_source">
                <el-radio value="LAST_IN">上次入库成本</el-radio>
                <el-radio value="LAST_OUT">上次出库成本</el-radio>
                <el-radio value="BALANCE">结存成本</el-radio>
                <el-radio value="REF_COST">参考成本</el-radio>
                <el-radio value="PUR_PRICE">采购价</el-radio>
              </el-radio-group>
            </div>
            <div class="opt-sub-block">
              <div class="sub-k">零成本出库取价：</div>
              <el-radio-group v-model="draft.zero_cost_out_source">
                <el-radio value="LAST_IN">上次入库成本</el-radio>
                <el-radio value="LAST_OUT">上次出库成本</el-radio>
                <el-radio value="BALANCE">结存成本</el-radio>
                <el-radio value="REF_COST">参考成本</el-radio>
                <el-radio value="PUR_PRICE">采购价</el-radio>
              </el-radio-group>
            </div>

            <div class="opt-q" style="margin-top: 14px">您需要启用 "手工确定出库成本" 吗？</div>
            <el-radio-group v-model="draft.manual_out_cost_enabled">
              <el-radio value="true">启用</el-radio>
              <el-radio value="false">不启用</el-radio>
            </el-radio-group>

            <div class="opt-q" style="margin-top: 14px">现存量报表支持快速调整库存数量、成本金额(随时可修改)</div>
            <el-radio-group v-model="draft.quick_adjust_stock_in_report">
              <el-radio value="true">是</el-radio>
              <el-radio value="false">否</el-radio>
            </el-radio-group>
          </div>
        </div>

        <!-- ========== 5. 资金设置 ========== -->
        <div v-else-if="activeGroup === 'FINANCE'" class="opt-group-wrap">
          <div v-for="item in FINANCE_RADIO_ITEMS" :key="item.key" class="opt-item" v-show="matchSearch(item.title + ' ' + (item.desc || ''))">
            <div class="opt-q">{{ item.title }}</div>
            <div v-if="item.desc" class="opt-sub">{{ item.desc }}</div>
            <el-radio-group v-model="draft[item.key]">
              <el-radio v-for="op in item.options" :key="op.value" :value="op.value">{{ op.label }}</el-radio>
            </el-radio-group>
          </div>

          <div class="opt-item" v-show="matchSearch('往来余额设置 结算客户信用 应收欠款 预收余额')">
            <div class="opt-q">往来余额设置（控制开单页往来单位下方及浮层中的字段展示，随时可修改）</div>
            <div class="opt-sub">勾选后开单页往来单位下方及往来余额浮层中会展示对应字段。</div>
            <el-checkbox-group v-model="multiVals.partner_balance_popup_fields" @change="syncCsv('partner_balance_popup_fields')">
              <el-checkbox value="CREDIT">结算客户信用</el-checkbox>
              <el-checkbox value="CREDIT_BAL">结算客户信用余额</el-checkbox>
              <el-checkbox value="BALANCE">往来余额</el-checkbox>
              <el-checkbox value="AR">应收欠款</el-checkbox>
              <el-checkbox value="PRE_AR">预收余额</el-checkbox>
              <el-checkbox value="AP">应付欠款</el-checkbox>
              <el-checkbox value="PRE_AP">预付余额</el-checkbox>
            </el-checkbox-group>
          </div>
        </div>

        <!-- ========== 6. 通用设置 ========== -->
        <div v-else-if="activeGroup === 'GENERAL'" class="opt-group-wrap">
          <div v-for="item in GENERAL_RADIO_ITEMS" :key="item.key" class="opt-item" v-show="matchSearch(item.title + ' ' + (item.desc || ''))">
            <div class="opt-q">{{ item.title }}</div>
            <div v-if="item.desc" class="opt-sub">{{ item.desc }}</div>
            <el-radio-group v-model="draft[item.key]">
              <el-radio v-for="op in item.options" :key="op.value" :value="op.value">{{ op.label }}</el-radio>
            </el-radio-group>
          </div>

          <div class="opt-item" v-show="matchSearch('基础数据 重复名称 停用 规格型号')">
            <div class="opt-q">基础数据</div>
            <div class="col-checks">
              <el-checkbox v-model="boolVals.allow_disable_partner_with_bal" @change="setOpt('allow_disable_partner_with_bal', String(boolVals.allow_disable_partner_with_bal))">
                往来单位有余额时可停用
              </el-checkbox>
              <el-checkbox v-model="boolVals.allow_duplicate_partner_name" @change="setOpt('allow_duplicate_partner_name', String(boolVals.allow_duplicate_partner_name))">
                允许相同名称的往来单位
              </el-checkbox>
              <el-checkbox v-model="boolVals.deny_dup_sku_name_spec" @change="setOpt('deny_dup_sku_name_spec', String(boolVals.deny_dup_sku_name_spec))">
                不允许相同商品名称、规格型号和材质的商品
              </el-checkbox>
            </div>
          </div>

          <div class="opt-item" v-show="matchSearch('商品模糊查询 往来单位模糊查询')">
            <div class="opt-q">商品模糊查询设置（至少选择一个，设置后第二天生效）</div>
            <el-checkbox-group v-model="multiVals.sku_fuzzy_fields" @change="syncCsv('sku_fuzzy_fields')">
              <el-checkbox value="BARCODE">条码</el-checkbox>
              <el-checkbox value="CODE">编码</el-checkbox>
              <el-checkbox value="NAME">名称</el-checkbox>
              <el-checkbox value="SPEC">规格型号</el-checkbox>
              <el-checkbox value="ALIAS">别名</el-checkbox>
              <el-checkbox value="BRAND">品牌</el-checkbox>
            </el-checkbox-group>

            <div class="opt-q" style="margin-top: 12px">往来单位模糊查询设置（至少选择一个，设置后第二天生效）</div>
            <el-checkbox-group v-model="multiVals.partner_fuzzy_fields" @change="syncCsv('partner_fuzzy_fields')">
              <el-checkbox value="CODE">编码</el-checkbox>
              <el-checkbox value="NAME">名称</el-checkbox>
              <el-checkbox value="SHORT_NAME">简称</el-checkbox>
              <el-checkbox value="CONTACT">联系人</el-checkbox>
              <el-checkbox value="MOBILE">联系人电话号码</el-checkbox>
              <el-checkbox value="ADDRESS">联系人到货地址</el-checkbox>
              <el-checkbox value="REGION">联系人所在地区</el-checkbox>
            </el-checkbox-group>
          </div>

          <div class="opt-item" v-show="matchSearch('小数位数 数量小数位 单价小数位 金额小数位')">
            <div class="opt-q">小数位数设置（有商品和单据后，只能调高小数位数）</div>
            <div class="opt-row">
              <span>数量小数位</span>
              <el-input-number v-model="numVals.qty_decimal_scale" :min="0" :max="6" size="small" @change="setOpt('qty_decimal_scale', String(numVals.qty_decimal_scale))" />
              <span style="margin-left: 16px">单价小数位</span>
              <el-input-number v-model="numVals.price_decimal_scale" :min="2" :max="6" size="small" @change="setOpt('price_decimal_scale', String(numVals.price_decimal_scale))" />
              <span style="margin-left: 16px">金额小数位</span>
              <el-input-number :model-value="2" disabled size="small" />
              <el-tag size="small" type="info">账务固定 2 位</el-tag>
            </div>
          </div>

          <div class="opt-item" v-show="matchSearch('表格字体行高设置 字号 行高')">
            <div class="opt-q">表格字体行高设置（保存后应用在所有单据、账簿、报表等页面的表格中）</div>
            <div class="opt-row" style="margin-bottom: 8px">
              <span>字体大小设置：</span>
              <el-radio-group v-model="draft.table_font_size">
                <el-radio value="DEFAULT">默认字号</el-radio>
                <el-radio value="LARGE">较大字号</el-radio>
                <el-radio value="XLARGE">特大字号</el-radio>
              </el-radio-group>
            </div>
            <div class="opt-row" style="margin-bottom: 10px">
              <span>表格高度设置：</span>
              <el-radio-group v-model="draft.table_row_height">
                <el-radio value="COMPACT">紧凑行高</el-radio>
                <el-radio value="MEDIUM">适中行高</el-radio>
                <el-radio value="LOOSE">宽松行高</el-radio>
              </el-radio-group>
            </div>
            <!-- 1:1 复刻好生意表格字号行高即时预览表 -->
            <table class="preview-table" :class="[`font-${draft.table_font_size}`, `row-${draft.table_row_height}`]">
              <thead>
                <tr>
                  <th>#</th>
                  <th>示例往来单位</th>
                  <th>联系人</th>
                  <th>联系电话</th>
                  <th>示例地址</th>
                </tr>
              </thead>
              <tbody>
                <tr><td>1</td><td>华东示范商贸行</td><td>张三</td><td>13800001001</td><td>示例示范区商务大道 88 号</td></tr>
                <tr><td>2</td><td>江南百货批发部</td><td>李四</td><td>13800001002</td><td>示例高新区物流园 3 栋</td></tr>
                <tr><td>3</td><td>星海日用百货店</td><td>王五</td><td>13800001003</td><td>示例经济开发区商贸街 16 号</td></tr>
              </tbody>
            </table>
          </div>
        </div>

        <!-- ========== 7. 安全设置 ========== -->
        <div v-else-if="activeGroup === 'SECURITY'" class="opt-group-wrap">
          <div class="opt-item" v-show="matchSearch('数据脱敏 重要字段脱敏展示')">
            <div class="opt-q">数据脱敏设置</div>
            <el-checkbox v-model="boolVals.mask_sensitive_fields" @change="setOpt('mask_sensitive_fields', String(boolVals.mask_sensitive_fields))">
              重要字段脱敏展示（无敏感字段权限的角色查看客户/供应商手机号与进价成本时自动脱敏）
            </el-checkbox>
          </div>
        </div>
      </section>
    </div>

    <!-- 底部固定通栏操作栏（1:1 复刻好生意「保存」「保存&刷新」） -->
    <div class="hsy-footer-bar">
      <el-button @click="load">重置未保存修改</el-button>
      <el-button type="primary" plain :loading="saving" @click="save(false)">保存</el-button>
      <el-button type="primary" :loading="saving" @click="save(true)">保存&amp;刷新</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'OptionsView' })

const GROUPS = [
  { code: 'MARKETING', label: '营销设置' },
  { code: 'PURCHASE', label: '采购设置' },
  { code: 'SALES', label: '销售设置' },
  { code: 'INVENTORY', label: '库存设置' },
  { code: 'FINANCE', label: '资金设置' },
  { code: 'GENERAL', label: '通用设置' },
  { code: 'SECURITY', label: '安全设置' }
]

const PURCHASE_RADIO_ITEMS = [
  { key: 'po_require_pr', title: '采购订单必须来源于采购申请(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'pur_receipt_require_po', title: '采购进货必须来源于采购订单(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'pur_return_require_source', title: '采购退货时必须有订单(随时可修改)', desc: '注：为是时，采购退货单必须来源于采购订单/原进货单', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'allow_over_receipt', title: '允许超采购订单数量进货(随时可修改)', desc: '注：为否时，订单生成进货单时数量必须小于等于订单数量', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }, { value: 'RATIO', label: '按比例控制超量执行' }] },
  { key: 'allow_over_so_purchase', title: '允许超销售订单数量进行采购(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'smart_replenishment_enabled', title: '是否启用智能补货？(随时可修改)', desc: '注：启用智能补货需规范设置最低最高库存、参考库存与可用量。', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'max_purchase_price_control', title: '您在采购填单审单时，是否进行[最高进价]管控(随时可修改)', options: [{ value: 'NONE', label: '不需要管控' }, { value: 'CONTROL', label: '管控' }] },
  { key: 'pur_duplicate_sku_prompt', title: '当手工录入时，录入重复的商品明细时，是否要进行提示？(只针对采购订单、进货单、采购申请单)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'pur_price_change_arrow', title: '采购单价格变化后在单据明细中是否显示上下箭头(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'zero_price_control', title: '是否启用单价为0控制(随时可修改)', desc: '注：开启后，采购订单、进货单单价（除赠品）为0不能保存', options: [{ value: 'false', label: '不控制' }, { value: 'true', label: '控制' }] },
  { key: 'allow_unapproved_po_deposit', title: '允许未生效的采购订单，按单付订金吗？(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'pur_apportion_by_in_date', title: '采购费用分摊时，按入库日期生成调整单？', options: [{ value: 'true', label: '是（按入库日期分别生成成本调整单）' }, { value: 'false', label: '否（取入库与费用单较大日期生成一张成本调整单）' }] }
]

const SALES_RADIO_ITEMS = [
  { key: 'direct_shipment_enabled', title: '您企业有直运业务吗？(可随时修改)', desc: '以销定采业务中，采购物资由供应商直接发运给客户（直运业务不控制库存）', options: [{ value: 'true', label: '有' }, { value: 'false', label: '没有' }] },
  { key: 'sale_quote_tax_included', title: '您在制作商品标准销售报价表时，是含税还是无税(随时可修改)', options: [{ value: 'false', label: '报价不含税' }, { value: 'true', label: '报价含税' }] },
  { key: 'handle_tax', title: '您在销售、采购开单时是否处理税金', desc: '注：不处理则在销货单、进货单中不显示票据类型', options: [{ value: 'false', label: '不处理税金' }, { value: 'true', label: '处理税金' }] },
  { key: 'min_sale_price_control', title: '您在销售填单审单时，是否进行[最低售价]管控(随时可修改)', options: [{ value: 'NONE', label: '不需要管控' }, { value: 'CONTROL', label: '管控' }] },
  { key: 'below_cost_control', title: '您在销售填单审单时，是否进行[低于成本]管控(随时可修改)', options: [{ value: 'NONE', label: '不需要管控' }, { value: 'WARN', label: '仅提示' }, { value: 'BLOCK', label: '严格管控，低于成本，无法保存' }] },
  { key: 'price_vs_history_prompt', title: '您在采购、销售填单审单时，是否进行[当前价格与历史交易价]提醒(随时可修改)', options: [{ value: 'false', label: '不需要提示' }, { value: 'true', label: '需要提示' }] },
  { key: 'sal_price_change_arrow', title: '销售单价格变化后在单据明细中是否显示上下箭头(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'sal_duplicate_sku_prompt', title: '当手工录入时，录入重复的商品明细时，是否要进行提示？(只针对销货单、销售订单)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'sal_limit_sku_control', title: '是否启用允限销商品控制？(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'e_waybill_print_enabled', title: '是否启用电子面单打印？(只针对销货单、销售订单)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'allow_over_quote_to_so', title: '允许超销售报价数量流转到销售订单(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'allow_over_delivery', title: '允许超销售订单数量执行(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'sal_delivery_require_so', title: '销售业务必须来源于销售订单(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'so_require_quote', title: '销售订单必须来源于销售报价单(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'sal_return_require_so', title: '退货时必须有订单(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'sal_return_require_source', title: '退货单必须有原单(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'sal_zero_price_control', title: '是否启用单价为0控制(随时可修改)', desc: '注：开启后，销售报价单、销售订单、销货单单价（除赠品）为0不能保存', options: [{ value: 'false', label: '不控制' }, { value: 'true', label: '控制' }] },
  { key: 'sal_sign_confirm_enabled', title: '是否启用签收功能', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] }
]

const FINANCE_RADIO_ITEMS = [
  { key: 'writeoff_mode', title: '您的进销单据和收付款单据的勾账方式是什么？(随时可修改)', desc: '应用于业务单据和收付款单据', options: [{ value: 'BY_DOCUMENT', label: '按单据（记录收的哪一笔单的钱）' }, { value: 'BY_DETAIL', label: '按明细（记录收的哪个商品的钱）' }, { value: 'BY_BALANCE', label: '按余额（只记录收客户的钱）' }] },
  { key: 'writeoff_strict_by_order', title: '您的核销规则是严格按照订单号核销吗？(随时可修改)', options: [{ value: 'true', label: '是（订单号必须相同）' }, { value: 'false', label: '否（结算往来单位一致即可）' }] },
  { key: 'writeoff_date_rule', title: '核销明细日期取值规则(随时可修改)', options: [{ value: 'SYSTEM_TIME', label: '取核销时的系统时间' }, { value: 'MAX_SOURCE_DATE', label: '取本次核销来源单据日期中的最大日期' }] },
  { key: 'init_partner_unique_control', title: '您的往来期初的数据是否控制数据唯一？(随时可修改)', options: [{ value: 'true', label: '按 往来单位+部门+项目+币种 控制唯一性' }, { value: 'false', label: '不控制唯一' }] },
  { key: 'modify_after_writeoff', title: '您的业务单据收付款并核销后，是否允许修改单据？(随时可修改)', options: [{ value: 'false', label: '不允许修改' }, { value: 'true', label: '允许修改' }] },
  { key: 'customer_credit_control', title: '您的销售业务是否需要客户信用控制？(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'payment_fee_enabled', title: '您的付款单是否有手续费管理？', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'ext_journal_allow_delete', title: '来源外系统对账单是否允许删除？', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'ext_journal_modify_control', title: '来源外系统对账单修改控制', options: [{ value: 'PARTIAL', label: '部分修改（允许修改摘要、收支类型、日期）' }, { value: 'DENY', label: '不允许修改' }] }
]

const GENERAL_RADIO_ITEMS: Array<{ key: string; title: string; desc?: string; options: { value: string; label: string }[] }> = [
  { key: 'multi_currency_enabled', title: '您是否启用多币种管理？', options: [{ value: 'true', label: '启用' }, { value: 'false', label: '不启用' }] },
  { key: 'sku_attribute_enabled', title: '您需要启用商品属性来管理商品档案吗？（如颜色、尺码多规格）', options: [{ value: 'true', label: '启用商品属性' }, { value: 'false', label: '不启用商品属性' }] },
  { key: 'serial_no_enabled', title: '您的企业需要启用序列号管理吗？', options: [{ value: 'true', label: '启用' }, { value: 'false', label: '不启用' }] },
  { key: 'allow_multi_sku_per_barcode', title: '企业经营中，是否允许一码多物？(随时可修改)', options: [{ value: 'true', label: '允许' }, { value: 'false', label: '不允许' }] },
  { key: 'scan_merge_same_sku_pc', title: '您填单扫描商品条码时，若发现商品明细相同，电脑端是否进行合并？', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'sku_match_mode', title: '电脑端商品参照中搜索商品时关键字匹配方式', options: [{ value: 'LEFT', label: '左匹配' }, { value: 'RIGHT', label: '右匹配' }, { value: 'FULL_FUZZY', label: '全模糊匹配' }] },
  { key: 'both_partner_code_rule', title: '客商编码规则（既是客户又是供应商）', options: [{ value: 'CUSTOMER', label: '跟随客户编码规则' }, { value: 'SUPPLIER', label: '跟随供应商编码规则' }] },
  { key: 'both_partner_audit_rule', title: '客商审批流规则', options: [{ value: 'CUSTOMER', label: '跟随客户' }, { value: 'SUPPLIER', label: '跟随供应商' }] },
  { key: 'doc_tab_open_mode', title: '查看单据设置(随时可修改，修改后只影响当前用户)', options: [{ value: 'PER_DOC', label: '每张单据打开一个页签' }, { value: 'PER_DOC_TYPE', label: '每类单据打开一个页签' }] },
  { key: 'partial_detail_perm_mode', title: '当单据只有部分明细数据权限时，如何处理？(随时可修改)', options: [{ value: 'DENY_ALL', label: '不允许显示单据详情' }, { value: 'FILTER_DETAILS', label: '可以显示单据详情，但只显示有权限的单据明细' }] },
  { key: 'field_layout_mode', title: '字段布局设置（应用到全部单据、档案、自定义表单）', options: [{ value: 'LEFT_RIGHT', label: '左右布局' }, { value: 'TOP_BOTTOM', label: '上下布局' }, { value: 'DYNAMIC', label: '动态布局' }] },
  { key: 'inline_create_partner_mode', title: '开单中 "新增往来单位" 设置', options: [{ value: 'MODAL', label: '在当前页面弹窗录入' }, { value: 'PAGE', label: '跳转页面录入' }] },
  { key: 'inline_create_sku_mode', title: '开单中 "新增商品" 设置', options: [{ value: 'MODAL', label: '在当前页面弹窗录入' }, { value: 'PAGE', label: '跳转页面录入' }] },
  { key: 'allow_print_unsaved_doc', title: '您允许未保存的单据打印吗？(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'draft_reopen_today_date', title: '业务草稿再次打开时，单据日期取当天(随时可修改)', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'cell_formula_calc_enabled', title: '您的企业需要开启数值单元格四则运算模式吗？', options: [{ value: 'true', label: '是' }, { value: 'false', label: '否' }] },
  { key: 'enum_enter_quick_create', title: '选择枚举档案值时是否允许回车新增一个枚举(随时可修改)', options: [{ value: 'true', label: '回车后直接新增' }, { value: 'false', label: '不允许直接新增，需在枚举档案增加后选择' }] }
]

const loading = ref(false)
const saving = ref(false)
const activeGroup = ref('MARKETING')
const searchKeyword = ref('')
const optionList = ref<any[]>([])
const optionMap = reactive<Record<string, any>>({})
const draft = reactive<Record<string, string>>({})

const numVals = reactive<Record<string, number>>({
  new_sku_days: 15,
  slow_moving_days: 90,
  sleep_customer_days: 90,
  lost_customer_days: 180,
  qty_decimal_scale: 4,
  price_decimal_scale: 6
})

const boolVals = reactive<Record<string, boolean>>({
  float_unit_conversion: false,
  allow_disable_partner_with_bal: false,
  allow_duplicate_partner_name: false,
  deny_dup_sku_name_spec: false,
  mask_sensitive_fields: true
})

const multiVals = reactive<Record<string, string[]>>({
  stock_warn_dims: [],
  avail_in_factors: [],
  avail_out_factors: [],
  partner_balance_popup_fields: [],
  sku_fuzzy_fields: [],
  partner_fuzzy_fields: []
})

function matchSearch(text: string) {
  const kw = searchKeyword.value.trim().toLowerCase()
  if (!kw) return true
  return text.toLowerCase().includes(kw)
}

function isLocked(key: string) {
  const o = optionMap[key]
  return Boolean(o?.isFrozen || o?.freezeTrigger === 'ALWAYS_LOCKED')
}

function setOpt(key: string, val: string) {
  draft[key] = val
}

function syncCsv(key: string) {
  draft[key] = (multiVals[key] || []).join(',')
}

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/system/options')
    optionList.value = data.data || []
    for (const o of optionList.value) {
      optionMap[o.optionKey] = o
      draft[o.optionKey] = o.optionValue
    }
    for (const k of Object.keys(numVals)) {
      numVals[k] = Number(draft[k] ?? numVals[k])
    }
    for (const k of Object.keys(boolVals)) {
      boolVals[k] = draft[k] === 'true'
    }
    for (const k of Object.keys(multiVals)) {
      multiVals[k] = (draft[k] || '').split(',').filter(Boolean)
    }
  } finally {
    loading.value = false
  }
}

function applyUiSettings() {
  document.body.classList.remove('table-font-large', 'table-font-xlarge', 'table-row-compact', 'table-row-medium', 'table-row-loose')
  if (draft.table_font_size === 'LARGE') document.body.classList.add('table-font-large')
  if (draft.table_font_size === 'XLARGE') document.body.classList.add('table-font-xlarge')
  if (draft.table_row_height === 'COMPACT') document.body.classList.add('table-row-compact')
  if (draft.table_row_height === 'LOOSE') document.body.classList.add('table-row-loose')
}

async function save(andRefresh: boolean) {
  saving.value = true
  try {
    const changed: Record<string, string> = {}
    for (const o of optionList.value) {
      if (isLocked(o.optionKey)) continue
      if (draft[o.optionKey] !== undefined && draft[o.optionKey] !== o.optionValue) {
        changed[o.optionKey] = draft[o.optionKey]
      }
    }
    if (Object.keys(changed).length === 0) {
      ElMessage.info('未检测到选项变更')
      if (andRefresh) window.location.reload()
      return
    }
    await http.put('/system/options', { options: changed })
    applyUiSettings()
    ElMessage.success(`已保存 ${Object.keys(changed).length} 项账套配置`)
    if (andRefresh) {
      window.location.reload()
    } else {
      await load()
    }
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.opt-body {
  flex: 1;
  display: flex;
  min-height: 0;
}

.opt-left-tabs {
  width: 156px;
  flex-shrink: 0;
  border-right: 1px solid #edf1f7;
  background: #fafbfd;
  padding: 12px 0;
  display: flex;
  flex-direction: column;
}

.opt-tab-btn {
  border: none;
  background: transparent;
  text-align: left;
  padding: 11px 20px;
  font-size: 14.5px;
  color: #4b5563;
  cursor: pointer;
  border-right: 3px solid transparent;
}

.opt-tab-btn:hover {
  color: #1a8cff;
  background: #f0f7ff;
}

.opt-tab-btn.active {
  color: #1a8cff;
  font-weight: 700;
  background: #edf6ff;
  border-right-color: #1a8cff;
}

.opt-content {
  flex: 1;
  padding: 16px 24px 24px;
  overflow-y: auto;
}

.opt-group-wrap {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.opt-item {
  padding-bottom: 14px;
  border-bottom: 1px dashed #ebeef5;
}

.opt-item:last-child {
  border-bottom: none;
}

.opt-q {
  font-size: 14.5px;
  font-weight: 600;
  color: #1f2937;
  margin-bottom: 8px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.opt-sub {
  font-size: 13px;
  color: #6b7280;
  margin: -4px 0 8px;
}

.opt-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 14px;
  color: #374151;
}

.opt-note {
  font-size: 13px;
  color: #6b7280;
}

.opt-sub-block {
  margin-top: 8px;
  padding: 8px 12px;
  background: #f9fafc;
  border-radius: 6px;
}

.sub-k {
  font-size: 13.5px;
  font-weight: 600;
  color: #374151;
  margin-bottom: 6px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.formula-box {
  display: inline-block;
  padding: 6px 12px;
  background: #edf6ff;
  color: #096dd9;
  font-weight: 600;
  font-size: 13px;
  border-radius: 6px;
  margin-bottom: 8px;
}

.col-radios,
.col-checks {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
}

.preview-table {
  width: 100%;
  max-width: 680px;
  border-collapse: collapse;
  border: 1px solid #e5eaf3;
}
.preview-table th,
.preview-table td {
  border: 1px solid #e5eaf3;
  text-align: left;
  padding: 8px 10px;
}
.preview-table th {
  background: #f5f7fa;
  font-weight: 600;
}
.preview-table.font-DEFAULT { font-size: 14px; }
.preview-table.font-LARGE { font-size: 15.5px; }
.preview-table.font-XLARGE { font-size: 17px; }
.preview-table.row-COMPACT td { padding: 4px 10px; }
.preview-table.row-MEDIUM td { padding: 8px 10px; }
.preview-table.row-LOOSE td { padding: 13px 10px; }
</style>
