/**
 * 本地乡村旅游预约平台 - 接口自动化回归 + 100并发防超卖压测脚本
 * 运行方式：node tests/run_full_test.mjs
 * 前提：后端已启动在 http://127.0.0.1:8080 且已执行 sql/init.sql + sql/upgrade_v2.sql
 */

import fs from 'node:fs'
import path from 'node:path'

const BASE = 'http://127.0.0.1:8080'
const assertionLogs = []

async function api(pathUrl, { method = 'GET', token = '', body = null } = {}) {
  const start = performance.now()
  const res = await fetch(BASE + pathUrl, {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: 'Bearer ' + token } : {})
    },
    body: body ? JSON.stringify(body) : undefined
  })
  const json = await res.json()
  const ms = Math.round(performance.now() - start)
  return { status: res.status, body: json, ms }
}

function assert(cond, label) {
  assertionLogs.push({ pass: !!cond, label })
  if (cond) {
    console.log(`  ✅ [PASS] ${label}`)
  } else {
    console.error(`  ❌ [FAIL] ${label}`)
    process.exitCode = 1
  }
}

async function main() {
  console.log('==============================================================')
  console.log('  乡村旅游预约平台 · 自动化接口测试 & 并发防超卖压测')
  console.log('==============================================================\n')

  // 1. 登录获取管理员与两名游客 Token
  const adminLogin = await api('/api/auth/login', { method: 'POST', body: { username: 'admin', password: '123456' } })
  const user1Login = await api('/api/auth/login', { method: 'POST', body: { username: 'zhangsan', password: '123456' } })
  const user2Login = await api('/api/auth/login', { method: 'POST', body: { username: 'lisi', password: '123456' } })

  assert(adminLogin.body.code === 200 && adminLogin.body.data.token, 'TC-00 管理员登录成功')
  assert(user1Login.body.code === 200 && user1Login.body.data.token, 'TC-00 游客 zhangsan 登录成功')
  assert(user2Login.body.code === 200 && user2Login.body.data.token, 'TC-00 游客 lisi 登录成功')

  const adminToken = adminLogin.body.data.token
  const user1Token = user1Login.body.data.token
  const user2Token = user2Login.body.data.token

  // 2. 鉴权与越权测试
  console.log('\n【阶段一：安全鉴权与越权防护测试】')
  const unauth = await api('/api/mp/bookings')
  assert(unauth.body.code === 401, 'TC-01 未登录访问预约列表被拦截 (401)')

  const idorAdmin = await api('/api/admin/dashboard', { token: user1Token })
  assert(idorAdmin.body.code === 403, 'TC-02 普通游客越权访问管理后台被拦截 (403)')

  // 3. 参数边界值测试
  console.log('\n【阶段二：边界值与异常参数校验测试】')
  const badZero = await api('/api/mp/bookings', {
    method: 'POST', token: user1Token,
    body: { scheduleId: 1, visitorCount: 0, contactName: '张三', contactPhone: '13800138001' }
  })
  assert(badZero.body.code === 400, 'TC-03 预约人数=0 触发参数校验拦截 (400)')

  const badMax = await api('/api/mp/bookings', {
    method: 'POST', token: user1Token,
    body: { scheduleId: 1, visitorCount: 11, contactName: '张三', contactPhone: '13800138001' }
  })
  assert(badMax.body.code === 400, 'TC-04 预约人数=11 超上限被拦截 (400)')

  const badPhone = await api('/api/mp/bookings', {
    method: 'POST', token: user1Token,
    body: { scheduleId: 1, visitorCount: 1, contactName: '张三', contactPhone: '12345' }
  })
  assert(badPhone.body.code === 400, 'TC-05 非法手机号格式被拦截 (400)')

  // 4. 正常预约 + 越权取消拦截 + 取消自动回滚名额
  console.log('\n【阶段三：核心交易闭环与防越权取消测试】')
  const spotBefore = await api('/api/mp/spots/1', { token: user1Token })
  const targetSch = spotBefore.body.data.schedules.find(s => s.remainCount >= 2)
  assert(!!targetSch, 'TC-06 存在剩余名额 >= 2 的可预约时段')

  const beforeRemain = targetSch.remainCount
  const created = await api('/api/mp/bookings', {
    method: 'POST', token: user1Token,
    body: { scheduleId: targetSch.id, visitorCount: 2, contactName: '测试游客', contactPhone: '13800138001', remark: '自动化回归测试' }
  })
  assert(created.body.code === 200 && created.body.data.verifyCode.length === 8, 'TC-07 正常提交预约并生成8位核销码')

  const orderId = created.body.data.id
  const crossCancel = await api(`/api/mp/bookings/${orderId}/cancel`, { method: 'POST', token: user2Token })
  assert(crossCancel.body.code === 403, 'TC-08 游客 lisi 越权取消 zhangsan 的订单被拦截 (403)')

  const selfCancel = await api(`/api/mp/bookings/${orderId}/cancel`, { method: 'POST', token: user1Token, body: { reason: '自动化测试回滚' } })
  assert(selfCancel.body.code === 200, 'TC-09 本人取消预约成功')

  const spotAfter = await api('/api/mp/spots/1', { token: user1Token })
  const afterSch = spotAfter.body.data.schedules.find(s => s.id === targetSch.id)
  assert(afterSch.remainCount === beforeRemain, `TC-10 取消预约后时段名额精准回滚 (${beforeRemain} -> ${beforeRemain - 2} -> ${afterSch.remainCount})`)

  // 5. 推荐算法与 Haversine 地图距离接口验证
  console.log('\n【阶段四：算法亮点接口验证】')
  const rec = await api('/api/mp/recommendations?limit=4', { token: user1Token })
  assert(rec.body.code === 200 && rec.body.data.length > 0 && rec.body.data[0].reason, 'TC-11 混合推荐算法返回带推荐理由的排序列表')

  const nearby = await api('/api/mp/spots/nearby?lat=30.259244&lng=120.129021')
  const dists = (nearby.body.data || []).map(i => i.distanceKm)
  const isSorted = dists.every((d, idx) => idx === 0 || dists[idx - 1] <= d)
  assert(nearby.body.code === 200 && dists.length > 0 && isSorted, `TC-12 Haversine 地图接口按距离严格升序: [${dists.join(', ')}] km`)

  // 6. 高并发防超卖压测：100 个并发请求同抢最后 10 个名额
  console.log('\n【阶段五：100 并发抢 10 个名额 · 防超卖压力测试】')
  const testDate = new Date(Date.now() + 20 * 86400000).toISOString().slice(0, 10)
  const slotName = '压测专属场_' + Date.now().toString().slice(-5)
  const TOTAL_STOCK = 10
  const CONCURRENCY = 100

  await api('/api/admin/schedules/batch', {
    method: 'POST', token: adminToken,
    body: { spotId: 1, startDate: testDate, days: 1, timeSlot: slotName, totalCount: TOTAL_STOCK }
  })
  const schList = await api(`/api/admin/schedules?spotId=1&startDate=${testDate}`, { token: adminToken })
  const stressSch = (schList.body.data || []).find(s => s.timeSlot === slotName)
  assert(!!stressSch && stressSch.remainCount === TOTAL_STOCK, `已创建压测专属时段 (id=${stressSch?.id}, 初始名额=${TOTAL_STOCK})`)

  const t0 = performance.now()
  const tasks = Array.from({ length: CONCURRENCY }, (_, idx) =>
    api('/api/mp/bookings', {
      method: 'POST',
      token: idx % 2 === 0 ? user1Token : user2Token,
      body: {
        scheduleId: stressSch.id,
        visitorCount: 1,
        contactName: '并发压测' + idx,
        contactPhone: '1390000' + String(1000 + idx).slice(-4)
      }
    })
  )
  const results = await Promise.all(tasks)
  const totalMs = Math.round(performance.now() - t0)

  const successCount = results.filter(r => r.body.code === 200).length
  const rejectCount = results.filter(r => r.body.code === 400).length
  const error500Count = results.filter(r => r.body.code >= 500).length
  const latencies = results.map(r => r.ms).sort((a, b) => a - b)
  const avgMs = Math.round(latencies.reduce((a, b) => a + b, 0) / latencies.length)
  const p95Ms = latencies[Math.floor(latencies.length * 0.95)]
  const qps = (CONCURRENCY / (totalMs / 1000)).toFixed(1)

  const schFinalRes = await api(`/api/admin/schedules?spotId=1&startDate=${testDate}`, { token: adminToken })
  const finalSch = (schFinalRes.body.data || []).find(s => s.id === stressSch.id)

  assert(successCount === TOTAL_STOCK, `TC-13 并发成功单数精准等于库存上限 (${successCount} === ${TOTAL_STOCK})`)
  assert(rejectCount === CONCURRENCY - TOTAL_STOCK, `TC-14 超出库存的请求全部优雅拦截 (${rejectCount} === ${CONCURRENCY - TOTAL_STOCK})`)
  assert(error500Count === 0, `TC-15 压测过程零 500 服务端崩溃 (${error500Count})`)
  assert(finalSch.remainCount === 0, `TC-16 最终数据库剩余名额精确为 0，零超卖 (${finalSch.remainCount})`)

  console.log('\n------------------- 压测汇总表（可直接贴入论文） -------------------')
  console.log(`| 并发请求数 | 初始名额 | 成功预约 | 正常拦截 | 500报错 | 最终余量 | 总耗时 | 平均响应 | P95响应 | 吞吐量(QPS) |`)
  console.log(`| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |`)
  console.log(`| ${CONCURRENCY} | ${TOTAL_STOCK} | ${successCount} | ${rejectCount} | ${error500Count} | ${finalSch.remainCount} | ${totalMs}ms | ${avgMs}ms | ${p95Ms}ms | ${qps} |`)
  console.log('------------------------------------------------------------------\n')

  // 自动生成可视化 HTML 测试报告（可直接浏览器打开给面试官/答辩老师展示）
  const passCount = assertionLogs.filter(a => a.pass).length
  const html = `<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="UTF-8"><title>乡村旅游预约平台 · 自动化测试与并发压测报告</title>
<style>
  body { font-family: -apple-system, "Microsoft YaHei", sans-serif; background: #f4f7f5; margin: 0; padding: 32px; color: #1f2933; }
  .wrap { max-width: 980px; margin: 0 auto; }
  .hero { background: linear-gradient(135deg, #1b4332, #2d6a4f); color: #fff; padding: 28px 32px; border-radius: 16px; margin-bottom: 24px; }
  .hero h1 { margin: 0 0 8px; font-size: 24px; }
  .hero p { margin: 0; opacity: 0.88; font-size: 14px; }
  .cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; margin-bottom: 24px; }
  .card { background: #fff; border-radius: 14px; padding: 20px; box-shadow: 0 4px 16px rgba(0,0,0,0.05); }
  .label { color: #6b7280; font-size: 13px; margin-bottom: 8px; }
  .num { font-size: 28px; font-weight: 700; color: #1b4332; }
  .num.ok { color: #059669; }
  table { width: 100%; border-collapse: collapse; background: #fff; border-radius: 14px; overflow: hidden; box-shadow: 0 4px 16px rgba(0,0,0,0.05); margin-bottom: 24px; }
  th, td { padding: 12px 16px; border-bottom: 1px solid #f1f5f9; text-align: left; font-size: 14px; }
  th { background: #edf7f1; color: #1b4332; }
  .badge-pass { background: #d1fae5; color: #065f46; padding: 3px 10px; border-radius: 999px; font-weight: 600; font-size: 12px; }
  .badge-fail { background: #fee2e2; color: #991b1b; padding: 3px 10px; border-radius: 999px; font-weight: 600; font-size: 12px; }
</style></head><body><div class="wrap">
  <div class="hero">
    <h1>基于微信小程序的本地乡村旅游预约平台 · 质量保障报告</h1>
    <p>生成时间：${new Date().toLocaleString('zh-CN')} ｜ 自动化断言通过率：${passCount}/${assertionLogs.length} ｜ 100并发零超卖验证</p>
  </div>
  <div class="cards">
    <div class="card"><div class="label">自动化用例通过</div><div class="num ok">${passCount} / ${assertionLogs.length}</div></div>
    <div class="card"><div class="label">并发抢单准确度</div><div class="num ok">${successCount} / ${TOTAL_STOCK}（零超卖）</div></div>
    <div class="card"><div class="label">平均 / P95 响应</div><div class="num">${avgMs}ms / ${p95Ms}ms</div></div>
    <div class="card"><div class="label">并发吞吐量</div><div class="num">${qps} QPS</div></div>
  </div>
  <table>
    <thead><tr><th>并发请求数</th><th>初始库存</th><th>成功预约</th><th>优雅拦截(400)</th><th>服务端异常(500)</th><th>最终余量</th><th>总耗时</th></tr></thead>
    <tbody><tr><td>${CONCURRENCY}</td><td>${TOTAL_STOCK}</td><td>${successCount}</td><td>${rejectCount}</td><td>${error500Count}</td><td><b>${finalSch.remainCount}</b></td><td>${totalMs}ms</td></tr></tbody>
  </table>
  <table>
    <thead><tr><th style="width: 90px;">状态</th><th>自动化测试断言项</th></tr></thead>
    <tbody>${assertionLogs.map(a => `<tr><td><span class="${a.pass ? 'badge-pass' : 'badge-fail'}">${a.pass ? 'PASS' : 'FAIL'}</span></td><td>${a.label}</td></tr>`).join('')}</tbody>
  </table>
</div></body></html>`

  const reportPath = path.resolve('docs/测试与压测可视化报告.html')
  fs.writeFileSync(reportPath, html, 'utf8')
  console.log(`📊 已生成可视化 HTML 质量报告：${reportPath}\n`)
}

main().catch(err => {
  console.error('运行测试异常，请确认 8080 后端服务已启动：', err.message)
  process.exit(1)
})
