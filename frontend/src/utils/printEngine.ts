export interface PrintFieldItem {
  fieldKey: string
  label: string
  visible: boolean
}

export interface PrintColumnItem {
  fieldKey: string
  label: string
  visible: boolean
  width: number
  align: 'left' | 'center' | 'right'
  showSum: boolean
}

export interface PrintDesignConfig {
  showCompanyName: boolean
  titleText: string
  titleFontSize: number
  fontSize: number
  headerCols: number
  showSeq: boolean
  showTableBorder: boolean
  showSummaryRow: boolean
  showAmountChinese: boolean
  minBodyRows: number
  showPageNumber: boolean
  showPrintTime: boolean
  footerNote: string
  watermarkText: string
  headerFields: PrintFieldItem[]
  bodyColumns: PrintColumnItem[]
  footerFields: PrintFieldItem[]
}

export interface SysPrintTemplateDTO {
  id: string
  docType: string
  templateName: string
  paperType: string
  orientation: 'PORTRAIT' | 'LANDSCAPE'
  paperWidthMm: number
  paperHeightMm: number
  marginTopMm: number
  marginBottomMm: number
  marginLeftMm: number
  marginRightMm: number
  isDefault: boolean
  isSystem: boolean
  designJson: string
  version: number
}

export interface PrintPayload {
  companyName: string
  header: Record<string, any>
  lines: Array<Record<string, any>>
  footer: Record<string, any>
  totalAmount?: number
}

export function parseDesignJson(raw: string): PrintDesignConfig {
  try {
    const parsed = JSON.parse(raw || '{}')
    return {
      showCompanyName: parsed.showCompanyName !== false,
      titleText: parsed.titleText || '业务单据',
      titleFontSize: Number(parsed.titleFontSize || 18),
      fontSize: Number(parsed.fontSize || 12),
      headerCols: Number(parsed.headerCols || 3),
      showSeq: parsed.showSeq !== false,
      showTableBorder: parsed.showTableBorder !== false,
      showSummaryRow: parsed.showSummaryRow !== false,
      showAmountChinese: parsed.showAmountChinese !== false,
      minBodyRows: Number(parsed.minBodyRows ?? 6),
      showPageNumber: parsed.showPageNumber !== false,
      showPrintTime: parsed.showPrintTime !== false,
      footerNote: parsed.footerNote ?? '',
      watermarkText: parsed.watermarkText ?? '',
      headerFields: Array.isArray(parsed.headerFields) ? parsed.headerFields : [],
      bodyColumns: Array.isArray(parsed.bodyColumns) ? parsed.bodyColumns : [],
      footerFields: Array.isArray(parsed.footerFields) ? parsed.footerFields : []
    }
  } catch {
    return {
      showCompanyName: true,
      titleText: '业务单据',
      titleFontSize: 18,
      fontSize: 12,
      headerCols: 3,
      showSeq: true,
      showTableBorder: true,
      showSummaryRow: true,
      showAmountChinese: true,
      minBodyRows: 6,
      showPageNumber: true,
      showPrintTime: true,
      footerNote: '',
      watermarkText: '',
      headerFields: [],
      bodyColumns: [],
      footerFields: []
    }
  }
}

export function numberToChineseCurrency(amount: number): string {
  const num = Number(amount || 0)
  if (!Number.isFinite(num) || num === 0) return '零元整'
  const neg = num < 0 ? '负' : ''
  const abs = Math.abs(num)
  const digits = ['零', '壹', '贰', '叁', '肆', '伍', '陆', '柒', '捌', '玖']
  const units = ['', '拾', '佰', '仟']
  const bigUnits = ['', '万', '亿', '兆']

  const fixed = abs.toFixed(2)
  const [intPart, decPart] = fixed.split('.')
  let result = ''

  if (Number(intPart) > 0) {
    let zeroCount = 0
    const len = intPart.length
    for (let i = 0; i < len; i++) {
      const n = Number(intPart[i])
      const pos = len - i - 1
      const q = Math.floor(pos / 4)
      const r = pos % 4
      if (n === 0) {
        zeroCount++
      } else {
        if (zeroCount > 0) result += '零'
        zeroCount = 0
        result += digits[n] + units[r]
      }
      if (r === 0 && zeroCount < 4) {
        result += bigUnits[q]
      }
    }
    result += '元'
  }

  const jiao = Number(decPart[0])
  const fen = Number(decPart[1])
  if (jiao === 0 && fen === 0) {
    result += '整'
  } else {
    if (jiao > 0) result += digits[jiao] + '角'
    else if (result) result += '零'
    if (fen > 0) result += digits[fen] + '分'
  }
  return neg + (result || '零元整')
}

function escHtml(v: any): string {
  return String(v ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

/** 构造预览用的仿真业务数据 */
export function buildMockPayload(docType: string, docLabel: string, companyName: string): PrintPayload {
  const today = new Date().toISOString().slice(0, 10)
  return {
    companyName: companyName || '生意通演示商贸有限公司',
    header: {
      docNo: `${docType.replace('INV_', '').slice(0, 3)}-${today.replace(/-/g, '')}-0001`,
      bizDate: today,
      warehouseId: '华东总仓',
      partnerId: '华东优选商贸有限公司',
      supplierId: '华东优选商贸有限公司',
      customerId: '阳光便利连锁超市',
      reasonEnumCode: '获赠入库',
      deptId: '供应链采购部',
      handlerId: '张经理',
      applicantId: '张经理',
      demandDate: today,
      receiveAddress: '安徽省宣城市宣州区商贸物流园 8 号库',
      remark: `${docLabel}打印效果模拟预览`,
      status: '已过账'
    },
    lines: [
      {
        skuId: '农夫山泉天然水 550ml*24瓶',
        skuCode: 'SKU-0001',
        spec: '550ml*24/箱',
        unitName: '箱',
        qty: '20.00',
        unitCost: '32.00',
        unitPrice: '38.00',
        amount: '640.00',
        remark: '赠品入库'
      },
      {
        skuId: '金龙鱼调和油 5L装',
        skuCode: 'SKU-0002',
        spec: '5L/桶',
        unitName: '桶',
        qty: '10.00',
        unitCost: '58.50',
        unitPrice: '69.00',
        amount: '585.00',
        remark: '新批次'
      },
      {
        skuId: '海天味极鲜特级酱油 1.9L',
        skuCode: 'SKU-0003',
        spec: '1.9L/瓶',
        unitName: '瓶',
        qty: '15.00',
        unitCost: '18.00',
        unitPrice: '23.00',
        amount: '270.00',
        remark: ''
      }
    ],
    footer: {
      createdByName: '演示管理员',
      createdAt: `${today} 10:28`,
      approvedByName: '王财务',
      approvedAt: `${today} 10:35`,
      signReceiver: '________________',
      remark: '验收无误'
    },
    totalAmount: 1495
  }
}

/** 将模板 + 单据数据渲染为纯净可嵌入预览或独立打印的 HTML 片段 */
export function renderPrintBodyHtml(design: PrintDesignConfig, payload: PrintPayload): string {
  const visibleHeaders = design.headerFields.filter((f) => f.visible)
  const visibleCols = design.bodyColumns.filter((c) => c.visible)
  const visibleFooters = design.footerFields.filter((f) => f.visible)

  const headerGrid = visibleHeaders
    .map((f) => {
      const val = payload.header[f.fieldKey] ?? ''
      return `<div class="p-h-item"><span class="p-h-lbl">${escHtml(f.label)}：</span><span class="p-h-val">${escHtml(val)}</span></div>`
    })
    .join('')

  const thCells = [
    design.showSeq ? `<th style="width:42px;text-align:center;">序号</th>` : '',
    ...visibleCols.map(
      (c) => `<th style="width:${c.width || 100}px;text-align:${c.align || 'left'};">${escHtml(c.label)}</th>`
    )
  ].join('')

  const dataRows = payload.lines || []
  const padCount = Math.max(0, (design.minBodyRows || 0) - dataRows.length)
  const bodyRowsHtml = [
    ...dataRows.map((row, idx) => {
      const cells = [
        design.showSeq ? `<td style="text-align:center;">${idx + 1}</td>` : '',
        ...visibleCols.map((c) => {
          const val = row[c.fieldKey] ?? row.ext?.[c.fieldKey] ?? ''
          return `<td style="text-align:${c.align || 'left'};">${escHtml(val)}</td>`
        })
      ].join('')
      return `<tr>${cells}</tr>`
    }),
    ...Array.from({ length: padCount }).map(() => {
      const emptyCells = [
        design.showSeq ? `<td>&nbsp;</td>` : '',
        ...visibleCols.map(() => `<td>&nbsp;</td>`)
      ].join('')
      return `<tr>${emptyCells}</tr>`
    })
  ].join('')

  let computedTotalAmount = payload.totalAmount
  if (computedTotalAmount === undefined) {
    computedTotalAmount = dataRows.reduce((acc, r) => acc + Number(r.amount || 0), 0)
  }

  let summaryRowHtml = ''
  if (design.showSummaryRow && visibleCols.length > 0) {
    const sumCells = [
      design.showSeq ? `<td style="text-align:center;font-weight:700;">合计</td>` : '',
      ...visibleCols.map((c, idx) => {
        if (!design.showSeq && idx === 0) return `<td style="font-weight:700;">合计</td>`
        if (c.showSum) {
          const sum = dataRows.reduce((acc, r) => acc + Number(r[c.fieldKey] ?? r.ext?.[c.fieldKey] ?? 0), 0)
          return `<td style="text-align:${c.align || 'right'};font-weight:700;">${sum.toFixed(2)}</td>`
        }
        return `<td></td>`
      })
    ].join('')
    summaryRowHtml = `<tr class="p-sum-row">${sumCells}</tr>`
  }

  const chineseAmtHtml = design.showAmountChinese
    ? `<div class="p-cn-amt"><strong>金额大写：</strong>${escHtml(numberToChineseCurrency(computedTotalAmount))} <span style="margin-left:18px;"><strong>小写：</strong>¥ ${Number(computedTotalAmount || 0).toFixed(2)}</span></div>`
    : ''

  const footerGrid = visibleFooters
    .map((f) => {
      const val = payload.footer[f.fieldKey] ?? payload.header[f.fieldKey] ?? ''
      return `<div class="p-f-item"><span>${escHtml(f.label)}：</span><span>${escHtml(val)}</span></div>`
    })
    .join('')

  const nowStr = new Date().toLocaleString('zh-CN', { hour12: false })
  const metaBar =
    design.showPrintTime || design.showPageNumber
      ? `<div class="p-meta-bar"><span>${design.showPrintTime ? `打印时间：${escHtml(nowStr)}` : ''}</span><span>${design.showPageNumber ? '第 1 页 / 共 1 页' : ''}</span></div>`
      : ''

  const watermarkHtml = design.watermarkText
    ? `<div class="p-watermark">${escHtml(design.watermarkText)}</div>`
    : ''

  return `
    <div class="syt-print-sheet" style="font-size:${design.fontSize}px;">
      ${watermarkHtml}
      <div class="p-title-wrap">
        ${design.showCompanyName ? `<div class="p-company">${escHtml(payload.companyName)}</div>` : ''}
        <div class="p-title" style="font-size:${design.titleFontSize}px;">${escHtml(design.titleText)}</div>
      </div>
      <div class="p-header-grid" style="grid-template-columns:repeat(${design.headerCols || 3}, minmax(0,1fr));">
        ${headerGrid}
      </div>
      <table class="p-table ${design.showTableBorder ? 'bordered' : 'borderless'}">
        <thead><tr>${thCells}</tr></thead>
        <tbody>
          ${bodyRowsHtml}
          ${summaryRowHtml}
        </tbody>
      </table>
      ${chineseAmtHtml}
      <div class="p-footer-grid">${footerGrid}</div>
      ${design.footerNote ? `<div class="p-note">${escHtml(design.footerNote)}</div>` : ''}
      ${metaBar}
    </div>
  `
}

export const PRINT_SHEET_CSS = `
.syt-print-sheet { position: relative; color: #111827; font-family: "Microsoft YaHei", "PingFang SC", sans-serif; line-height: 1.5; }
.p-watermark { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; font-size: 46px; font-weight: 800; color: rgba(0,0,0,0.06); transform: rotate(-22deg); pointer-events: none; user-select: none; }
.p-title-wrap { text-align: center; margin-bottom: 10px; }
.p-company { font-size: 13px; color: #374151; letter-spacing: 1px; margin-bottom: 2px; }
.p-title { font-weight: 700; letter-spacing: 3px; color: #000; border-bottom: 2px solid #111827; display: inline-block; padding: 0 18px 3px; }
.p-header-grid { display: grid; gap: 4px 14px; margin-bottom: 8px; }
.p-h-item { display: flex; gap: 2px; word-break: break-all; }
.p-h-lbl { color: #374151; white-space: nowrap; }
.p-h-val { color: #111827; font-weight: 500; }
.p-table { width: 100%; border-collapse: collapse; margin-bottom: 6px; }
.p-table th, .p-table td { padding: 4px 6px; word-break: break-all; }
.p-table.bordered th, .p-table.bordered td { border: 1px solid #374151; }
.p-table.borderless th { border-top: 1px solid #374151; border-bottom: 1px solid #374151; }
.p-table.borderless td { border-bottom: 1px dashed #d1d5db; }
.p-table thead th { background: #f3f4f6; font-weight: 700; }
.p-sum-row td { background: #fafafa; }
.p-cn-amt { padding: 4px 6px; border: 1px solid #374151; border-top: none; margin-top: -6px; margin-bottom: 8px; font-size: 0.95em; }
.p-footer-grid { display: grid; grid-template-columns: repeat(3, minmax(0,1fr)); gap: 6px 14px; margin-top: 8px; }
.p-f-item { display: flex; gap: 4px; align-items: baseline; }
.p-f-item span:first-child { white-space: nowrap; color: #374151; }
.p-note { margin-top: 8px; font-size: 0.9em; color: #374151; border-top: 1px dashed #9ca3af; padding-top: 4px; }
.p-meta-bar { display: flex; justify-content: space-between; margin-top: 8px; font-size: 0.85em; color: #6b7280; }
`

/** 弹出浏览器原生打印窗口（支持直接打印机输出或另存为 PDF） */
export function openPrintWindow(tpl: SysPrintTemplateDTO, payload: PrintPayload) {
  const design = parseDesignJson(tpl.designJson)
  const bodyHtml = renderPrintBodyHtml(design, payload)
  const w = tpl.orientation === 'LANDSCAPE' && tpl.paperWidthMm < tpl.paperHeightMm ? tpl.paperHeightMm : tpl.paperWidthMm
  const h = tpl.orientation === 'LANDSCAPE' && tpl.paperWidthMm < tpl.paperHeightMm ? tpl.paperWidthMm : tpl.paperHeightMm

  const win = window.open('', '_blank', 'width=960,height=720')
  if (!win) return false
  win.document.write(`<!doctype html>
<html lang="zh-CN">
<head>
  <meta charset="utf-8" />
  <title>${escHtml(design.titleText)} - ${escHtml(tpl.templateName)}</title>
  <style>
    @page {
      size: ${w}mm ${h}mm;
      margin: ${tpl.marginTopMm}mm ${tpl.marginRightMm}mm ${tpl.marginBottomMm}mm ${tpl.marginLeftMm}mm;
    }
    body { margin: 0; padding: 12px; background: #fff; }
    ${PRINT_SHEET_CSS}
    @media print {
      body { padding: 0; }
      .no-print { display: none !important; }
    }
    .no-print {
      display: flex; justify-content: flex-end; gap: 8px;
      padding: 8px 12px; margin-bottom: 12px; background: #f8fafc; border-bottom: 1px solid #e5e7eb;
    }
    .no-print button {
      padding: 6px 14px; border-radius: 4px; border: 1px solid #d1d5db; background: #fff; cursor: pointer; font-size: 13px;
    }
    .no-print button.primary {
      background: #1890ff; border-color: #1890ff; color: #fff;
    }
  </style>
</head>
<body>
  <div class="no-print">
    <button onclick="window.close()">关闭</button>
    <button class="primary" onclick="window.print()">立即打印 / 导出 PDF</button>
  </div>
  ${bodyHtml}
</body>
</html>`)
  win.document.close()
  return true
}
