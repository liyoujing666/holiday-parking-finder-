const BASE = process.env.API_BASE || 'http://127.0.0.1:8080';
let checks = 0;
const notes = [];
function pass(label) { checks++; console.log('PASS', label); }
function assert(cond, message) { if (!cond) throw new Error('ASSERT: ' + message); }
async function call(method, path, body, token) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = 'Bearer ' + token;
  const res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { /* non-JSON diagnostic */ }
  return { status: res.status, json, text };
}
function ok(r, label) {
  if (r.status < 200 || r.status >= 300 || !r.json || r.json.code !== 0) {
    throw new Error(`${label}: expected success, got HTTP ${r.status}: ${r.text.slice(0, 600)}`);
  }
  pass(label);
  return r.json.data;
}
function expectStatus(r, status, label) {
  if (r.status !== status || !r.json || (status >= 400 && r.json.code === 0)) {
    throw new Error(`${label}: expected HTTP ${status} with error envelope, got ${r.status}: ${r.text.slice(0, 600)}`);
  }
  pass(label + ` -> ${status}`);
}

try {
  // ---------- public reads ----------
  const destinations = ok(await call('GET', '/api/destinations'), 'GET destinations');
  assert(Array.isArray(destinations) && destinations.length === 26, 'seed should expose 26 destinations');
  const destination = destinations.find(d => d.name === '拙政园') || destinations[0];
  notes.push(`destination: ${destination.name} (${destination.district})`);

  const cal = ok(await call('GET', '/api/calendar?year=2026&month=12'), 'GET calendar 2026-12');
  assert(cal.days.length === 31, 'December 2026 must have 31 days');
  assert(cal.days.filter(d => d.dayType === 'WEEKEND').length === 8, 'December 2026 should have 8 derived weekend days');
  const today = cal.today;
  notes.push(`today: ${today}; calendar month: ${cal.monthLabel}`);
  expectStatus(await call('GET', '/api/calendar?year=2026&month=13'), 400, 'GET calendar rejects month 13');

  const openLots = ok(await call('GET', '/api/lots'), 'GET open parking lots');
  assert(openLots.length >= 30 && openLots.every(l => l.status === 'OPEN'), 'open lots list should only contain OPEN lots');
  const lot = openLots[0];

  const detail = ok(await call('GET', `/api/lots/${lot.id}?date=${today}`), 'GET parking lot detail with forecast');
  assert(detail.hourlyForecasts.length === 24, 'detail must include 24 hourly forecast records');
  assert(detail.nearbyDestinations.length > 0, 'detail should include nearby destinations');
  for (const h of detail.hourlyForecasts) {
    assert(Number.isInteger(h.predictedFreeSpaces) && h.predictedFreeSpaces >= 0 && h.predictedFreeSpaces <= lot.totalSpaces, 'forecast free out of bounds at hour ' + h.hour);
    assert(h.freeRangeLow <= h.predictedFreeSpaces && h.predictedFreeSpaces <= h.freeRangeHigh, 'forecast range must contain point forecast');
    assert(h.confidence > 0 && h.confidence <= 1, 'confidence out of bounds');
  }
  notes.push(`lot detail hours / confidence range: ${detail.hourlyForecasts.length} / ${Math.min(...detail.hourlyForecasts.map(h => h.confidence))}–${Math.max(...detail.hourlyForecasts.map(h => h.confidence))}`);
  expectStatus(await call('GET', '/api/lots/999999'), 404, 'GET nonexistent lot');

  // ---------- recommendations ----------
  const futureDate = (() => {
    const d = new Date(today + 'T12:00:00');
    d.setDate(d.getDate() + 1);
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  })();
  const recRequest = {
    destinationId: destination.id, date: futureDate, hour: 14, durationHours: 4,
    preference: 'PRICE', maxWalkMeters: 10000, requireCharging: false, requireAccessible: false, minFreeSpaces: 0, limit: 5,
  };
  const rec = ok(await call('POST', '/api/recommendations', recRequest), 'POST recommendation');
  assert(rec.recommendations.length > 0 && rec.recommendations.length <= 5, 'recommendation should return 1..5 items');
  assert(rec.maxWalkMeters === 10000, 'maxWalkMeters must be honored (not ignored)');
  assert(rec.recommendations.every(i => i.distanceMeters <= recRequest.maxWalkMeters), 'maxWalkMeters hard filter violated');
  for (const item of rec.recommendations) {
    assert(item.predictedFreeSpaces === undefined || true, 'noop');
    assert(item.forecast && item.forecast.predictedFreeSpaces >= 0, 'recommendation forecast missing');
    assert(item.estimatedPrice >= 0 && item.matchScore >= 0 && item.matchScore <= 100, 'recommendation scores/price invalid');
  }
  notes.push(`recommendation ${rec.destination.name} ${futureDate} ${rec.hour}:00 -> ${rec.recommendations.length} candidates; top: ${rec.recommendations[0].lot.name}, score ${rec.recommendations[0].matchScore}, walk ${rec.recommendations[0].distanceMeters}m, est ¥${rec.recommendations[0].estimatedPrice}`);
  const recCharging = ok(await call('POST', '/api/recommendations', { ...recRequest, requireCharging: true, maxWalkMeters: 10000 }), 'POST recommendation with charging hard filter');
  assert(recCharging.recommendations.every(i => i.lot.hasCharging === true), 'charging filter violated');
  expectStatus(await call('POST', '/api/recommendations', { ...recRequest, date: '2020-01-01' }), 400, 'POST recommendation for past date');
  expectStatus(await call('POST', '/api/recommendations', { ...recRequest, destinationId: 999999 }), 404, 'POST recommendation for nonexistent destination');

  // ---------- holiday parking assurance plan ----------
  const planRequest = { ...recRequest, preference: 'BALANCED', maxWalkMeters: 10000, hour: 14, limit: 3 };
  const plan = ok(await call('POST', '/api/plans/parking', planRequest), 'POST parking assurance plan');
  assert(plan.primary && plan.backup, 'plan should provide a primary and a different backup when several candidates pass');
  assert(plan.primary.lot.id !== plan.backup.lot.id, 'backup must be a different parking lot');
  assert(plan.primary.forecast.freeRangeLow <= plan.primary.forecast.predictedFreeSpaces
    && plan.primary.forecast.predictedFreeSpaces <= plan.primary.forecast.freeRangeHigh, 'primary forecast interval must contain its point forecast');
  assert(plan.bufferSpaces === plan.primary.forecast.freeRangeLow, 'buffer must equal the primary conservative forecast lower bound');
  assert(plan.protectionLabel === '双点保障', 'two distinct choices should be labelled as dual protection');
  assert(Array.isArray(plan.alternatives) && plan.alternatives.length <= 3, 'plan should return at most three shift suggestions');
  assert(plan.alternatives.every((item, index) => item.hour !== planRequest.hour && item.gainSpaces > 0
    && item.hour >= 0 && item.hour <= 23 && (index === 0 || plan.alternatives[index - 1].gainSpaces >= item.gainSpaces)), 'alternatives should be positive-gain, not at the requested hour, and sorted by gain');
  assert(plan.actions.length >= 3 && plan.summary.includes('备选') && plan.headline.includes('首选'), 'plan should include actionable steps and explain both choices');
  notes.push(`assurance plan ${plan.date} ${plan.hour}:00 -> primary ${plan.primary.lot.name}, backup ${plan.backup.lot.name}, ${plan.protectionLabel}, ${plan.alternatives.length} peak-shift suggestions`);
  const singlePlan = ok(await call('POST', '/api/plans/parking', { ...planRequest, requireCharging: true, maxWalkMeters: 300 }), 'POST constrained plan with narrower candidate set');
  assert(singlePlan.primary === null
    ? singlePlan.protectionLabel === '暂无方案' && singlePlan.alternatives.length === 0
    : singlePlan.backup === null
      ? singlePlan.protectionLabel === '重点准备'
      : singlePlan.backup.lot.id !== singlePlan.primary.lot.id && singlePlan.protectionLabel === '双点保障', 'constrained plan must keep an internally consistent primary/backup set');
  expectStatus(await call('POST', '/api/plans/parking', { ...planRequest, destinationId: 999999 }), 404, 'plan rejects nonexistent destination');
  expectStatus(await call('POST', '/api/plans/parking', { ...planRequest, hour: 24 }), 400, 'plan rejects invalid arrival hour');

  // ---------- rule-based assistant ----------
  const assistant = ok(await call('POST', '/api/assistant/interpret', { message: '明天下午2点去拙政园，玩4小时，想找便宜点的停车场' }), 'POST assistant natural-language query');
  assert(assistant.understood === true && assistant.recommendation && assistant.recommendation.recommendations.length > 0, 'assistant should produce recommendation');
  notes.push(`assistant: ${assistant.reply}`);
  const assistant2 = ok(await call('POST', '/api/assistant/interpret', { message: '明天下午两点去苏州博物馆西馆，想找有充电桩的停车场，预算有限' }), 'POST assistant with charging + price preference');
  assert(assistant2.understood === true && assistant2.criteria.requireCharging === true, 'assistant should extract charging requirement');
  notes.push(`assistant 2 criteria: date=${assistant2.criteria.date}, hour=${assistant2.criteria.hour}, preference=${assistant2.criteria.preference}, charging=${assistant2.criteria.requireCharging}`);
  const assistant3 = ok(await call('POST', '/api/assistant/interpret', { message: '拙政园附近哪个停车场有母婴室？' }), 'POST assistant unsupported facility reply');
  assert(assistant3.reply.length > 0, 'assistant must reply');

  // ---------- authentication ----------
  expectStatus(await call('POST', '/api/auth/login', { username: 'admin', password: 'wrong-password-1' }), 401, 'login with wrong password rejected');
  expectStatus(await call('GET', '/api/auth/me'), 401, 'me without token rejected');
  expectStatus(await call('GET', '/api/auth/me', undefined, 'not-a-jwt'), 401, 'me with invalid token rejected');
  const admin = ok(await call('POST', '/api/auth/login', { username: 'admin', password: 'Admin@123' }), 'admin login');
  assert(admin.token && admin.tokenType === 'Bearer' && admin.user.role === 'ADMIN', 'admin auth contract');
  const demo = ok(await call('POST', '/api/auth/login', { username: 'demo', password: 'Demo@123' }), 'demo user login');
  assert(demo.user.role === 'USER', 'demo should be USER');
  const me = ok(await call('GET', '/api/auth/me', undefined, demo.token), 'GET /api/auth/me with JWT');
  assert(me.username === 'demo', 'me should echo principal');
  expectStatus(await call('GET', '/api/admin/overview', undefined, demo.token), 403, 'USER blocked from admin API');
  expectStatus(await call('GET', '/api/favorites'), 401, 'favorites require login');

  const suffix = String(Date.now()).slice(-8);
  const username = `smoke_${suffix}`;
  const registered = ok(await call('POST', '/api/auth/register', { username, nickname: '接口验收临时用户', password: 'Smoke123' }), 'register new user');
  assert(registered.user.username === username && registered.user.role === 'USER' && !('passwordHash' in registered.user), 'registration must return safe USER DTO');
  ok(await call('GET', '/api/auth/me', undefined, registered.token), 'new user token works for /me');
  expectStatus(await call('POST', '/api/auth/register', { username, nickname: '重复用户', password: 'Smoke123' }), 409, 'duplicate username rejected');
  expectStatus(await call('POST', '/api/auth/register', { username: 'bad name', nickname: 'x', password: '123' }), 400, 'invalid registration rejected');
  expectStatus(await call('POST', '/api/auth/login', { username, password: 'Smoke123' }), 200, 'new user can log in with password');

  // ---------- favorites ----------
  const favBefore = ok(await call('GET', '/api/favorites', undefined, demo.token), 'GET favorites');
  const favLot = openLots.find(l => !favBefore.some(f => f.lot.id === l.id));
  assert(favLot, 'need one un-favorited lot for the test');
  const favAdded = ok(await call('POST', `/api/favorites/${favLot.id}`, undefined, demo.token), 'POST favorite add');
  assert(favAdded.lot.id === favLot.id, 'favorite returns lot');
  ok(await call('POST', `/api/favorites/${favLot.id}`, undefined, demo.token), 'POST favorite duplicate is idempotent');
  const favAfterAdd = ok(await call('GET', '/api/favorites', undefined, demo.token), 'GET favorites after add');
  assert(favAfterAdd.length === favBefore.length + 1 && favAfterAdd.filter(f => f.lot.id === favLot.id).length === 1, 'favorite count must increase by exactly one');
  expectStatus(await call('POST', '/api/favorites/999999', undefined, demo.token), 404, 'favorite nonexistent lot');
  ok(await call('DELETE', `/api/favorites/${favLot.id}`, undefined, demo.token), 'DELETE favorite');
  const favAfterDelete = ok(await call('GET', '/api/favorites', undefined, demo.token), 'GET favorites after remove');
  assert(favAfterDelete.length === favBefore.length && !favAfterDelete.some(f => f.lot.id === favLot.id), 'favorite should be removed');
  ok(await call('DELETE', `/api/favorites/${favLot.id}`, undefined, demo.token), 'DELETE favorite again is idempotent');

  // ---------- reports and admin review ----------
  const mineBefore = ok(await call('GET', '/api/reports/mine?page=1&size=10', undefined, demo.token), 'GET my reports');
  const repFree = Math.min(3, lot.totalSpaces);
  const reportId = ok(await call('POST', '/api/reports', { lotId: lot.id, reportedFree: repFree, remark: '自动化接口验收：第一轮核验余位' }, demo.token), 'POST create parking report');
  assert(typeof reportId === 'number' && reportId > 0, 'report create returns generated id');
  expectStatus(await call('POST', '/api/reports', { lotId: lot.id, reportedFree: lot.totalSpaces + 1, remark: '超限' }, demo.token), 400, 'report greater than totalSpaces rejected');
  expectStatus(await call('POST', '/api/reports', { lotId: lot.id, reportedFree: -1, remark: '负数' }, demo.token), 400, 'negative report rejected');
  expectStatus(await call('POST', '/api/reports', { lotId: 999999, reportedFree: 1 }, demo.token), 404, 'report for nonexistent lot rejected');
  const mineAfter = ok(await call('GET', '/api/reports/mine?page=1&size=10', undefined, demo.token), 'GET my reports after create');
  assert(mineAfter.total === mineBefore.total + 1 && mineAfter.records.some(r => r.id === reportId && r.status === 'PENDING'), 'created report must be PENDING in my list');

  const overviewBefore = ok(await call('GET', '/api/admin/overview', undefined, admin.token), 'GET admin overview');
  assert(overviewBefore.pendingReportCount >= 1 && overviewBefore.pendingReports.some(r => r.id === reportId), 'pending report should be in overview');
  assert(overviewBefore.lotCount === 37 && overviewBefore.destinationCount === 26 && overviewBefore.openLotCount >= 30, 'overview seeded counts');
  notes.push(`admin overview before: lots ${overviewBefore.lotCount}, open ${overviewBefore.openLotCount}, pending ${overviewBefore.pendingReportCount}, users ${overviewBefore.userCount}`);
  const pendingPage = ok(await call('GET', '/api/admin/reports?status=PENDING&page=1&size=50', undefined, admin.token), 'GET admin pending reports');
  assert(pendingPage.records.some(r => r.id === reportId), 'new report visible in admin queue');
  expectStatus(await call('GET', '/api/admin/reports?status=BOGUS', undefined, admin.token), 400, 'invalid report status filter rejected');

  const freeBeforeApprove = ok(await call('GET', `/api/admin/lots/${lot.id}`, undefined, admin.token), 'GET admin lot before review').freeSpaces;
  ok(await call('POST', `/api/admin/reports/${reportId}/review`, { status: 'APPROVED', reviewNote: '自动化接口验收：现场余位核对通过' }, admin.token), 'POST approve report');
  const lotAfterApprove = ok(await call('GET', `/api/admin/lots/${lot.id}`, undefined, admin.token), 'GET admin lot after approval');
  assert(lotAfterApprove.freeSpaces === repFree, `approved report must update freeSpaces: before ${freeBeforeApprove}, expected ${repFree}, got ${lotAfterApprove.freeSpaces}`);
  notes.push(`lot ${lot.id} free spaces: ${freeBeforeApprove} -> ${lotAfterApprove.freeSpaces} after approved report`);
  expectStatus(await call('POST', `/api/admin/reports/${reportId}/review`, { status: 'REJECTED', reviewNote: '重复审核应失败' }, admin.token), 409, 'second review of same report rejected with conflict');
  const publicAfterApprove = ok(await call('GET', `/api/lots/${lot.id}?date=${today}`), 'GET public lot detail after approval');
  assert(publicAfterApprove.lot.freeSpaces === repFree && publicAfterApprove.recentReports.some(r => r.id === reportId), 'approved report visible publicly and current free spaces updated');
  const reportId2 = ok(await call('POST', '/api/reports', { lotId: lot.id, reportedFree: Math.min(1, lot.totalSpaces), remark: '自动化接口验收：第二轮将被驳回' }, demo.token), 'POST create second report');
  ok(await call('POST', `/api/admin/reports/${reportId2}/review`, { status: 'REJECTED', reviewNote: '信息与现场不符，暂不采纳' }, admin.token), 'POST reject report');
  const lotAfterReject = ok(await call('GET', `/api/admin/lots/${lot.id}`, undefined, admin.token), 'GET admin lot after rejection');
  assert(lotAfterReject.freeSpaces === repFree, 'rejected report must not change freeSpaces');
  expectStatus(await call('POST', '/api/admin/reports/999999/review', { status: 'APPROVED' }, admin.token), 404, 'review nonexistent report');
  expectStatus(await call('POST', `/api/admin/reports/${reportId2}/review`, { status: 'PENDING' }, admin.token), 400, 'review target status only APPROVED/REJECTED');
  const mineFinal = ok(await call('GET', '/api/reports/mine?page=1&size=50', undefined, demo.token), 'GET my reports final statuses');
  assert(mineFinal.records.some(r => r.id === reportId && r.status === 'APPROVED' && r.reviewedAt) && mineFinal.records.some(r => r.id === reportId2 && r.status === 'REJECTED'), 'review statuses persisted');

  // ---------- admin lot CRUD ----------
  const code = `SMOKE-${suffix.slice(-5)}`;
  const newLotBody = {
    code, name: '自动化验收临时停车场', district: '姑苏区', address: '苏州市姑苏区自动化验收测试地址（非真实地点）',
    longitude: 120.620000, latitude: 31.310000, totalSpaces: 120, freeSpaces: 50,
    pricePerHour: 8.00, dailyCap: 0.00, openHours: '07:00-22:00',
    hasCharging: true, hasAccessible: false, hasGuard: true, operator: '自动化验收', dataSource: '接口测试临时录入', notice: '该记录会在验收后删除', status: 'OPEN',
  };
  const created = ok(await call('POST', '/api/admin/lots', newLotBody, admin.token), 'POST admin create lot');
  assert(created.id > 37 && created.code === code && created.freeSpaces === 50 && created.hasCharging === true, 'created lot echoes normalized fields');
  expectStatus(await call('POST', '/api/admin/lots', newLotBody, admin.token), 409, 'duplicate lot code rejected');
  const adminSearch = ok(await call('GET', `/api/admin/lots?keyword=${encodeURIComponent(code)}&page=1&size=10`, undefined, admin.token), 'GET admin lots search by keyword');
  assert(adminSearch.total === 1 && adminSearch.records[0].id === created.id, 'new lot searchable');
  const newDetail = ok(await call('GET', `/api/lots/${created.id}?date=${today}`), 'GET new lot detail (default forecast curves)');
  assert(newDetail.hourlyForecasts.length === 24 && newDetail.hourlyForecasts.some(h => h.confidence <= 0.68), 'new lot must have 24-hour default curve with small-sample confidence cap');
  notes.push(`new lot ${created.id} (${code}) default curve 24h generated`);
  const updated = ok(await call('PUT', `/api/admin/lots/${created.id}`, { ...newLotBody, name: '自动化验收临时停车场（已更新）', totalSpaces: 150, freeSpaces: 70, pricePerHour: 9.50, dailyCap: 50.00, status: 'MAINTENANCE', hasAccessible: true }, admin.token), 'PUT admin update lot');
  assert(updated.name.endsWith('（已更新）') && updated.totalSpaces === 150 && updated.freeSpaces === 70 && updated.status === 'MAINTENANCE' && updated.dailyCap === 50.00 && updated.hasAccessible === true, 'updated fields persisted');
  expectStatus(await call('PUT', `/api/admin/lots/${created.id}`, { ...newLotBody, totalSpaces: 10, freeSpaces: 11 }, admin.token), 400, 'update with freeSpaces > totalSpaces rejected');
  expectStatus(await call('PUT', `/api/admin/lots/${created.id}`, { ...newLotBody, openHours: '22:00-07:00' }, admin.token), 400, 'overnight/reversed open hours rejected');
  expectStatus(await call('POST', '/api/admin/lots', { ...newLotBody, code: `BAD-${suffix.slice(-5)}`, openHours: 'not-a-range' }, admin.token), 400, 'create with malformed open hours rejected');
  ok(await call('DELETE', `/api/admin/lots/${created.id}`, undefined, admin.token), 'DELETE admin lot');
  expectStatus(await call('GET', `/api/admin/lots/${created.id}`, undefined, admin.token), 404, 'deleted lot no longer exists');
  expectStatus(await call('POST', '/api/admin/lots', { ...newLotBody, openHours: 'not-a-range' }, admin.token), 400, 'create malformed after deleted code still rejected');
  notes.push(`new lot ${created.id} created -> updated -> deleted`);

  // ---------- admin holiday maintenance ----------
  const holidayDate = '2028-01-02';
  const upserted = ok(await call('POST', '/api/admin/holidays', { date: holidayDate, dayType: 'HOLIDAY', holidayName: '自动化验收假日', description: '临时测试记录' }, admin.token), 'POST admin upsert HOLIDAY');
  assert(upserted.calendarDate === holidayDate && upserted.dayType === 'HOLIDAY' && upserted.holidayName === '自动化验收假日', 'holiday record returned');
  let holidays = ok(await call('GET', '/api/admin/holidays?from=2028-01-01&to=2028-01-07', undefined, admin.token), 'GET admin holidays in range');
  assert(holidays.some(h => h.calendarDate === holidayDate && h.dayType === 'HOLIDAY'), 'new explicit holiday listed');
  let month2028 = ok(await call('GET', '/api/calendar?year=2028&month=1'), 'GET public calendar reflects admin explicit holiday');
  assert(month2028.days.find(d => d.date === holidayDate)?.dayType === 'HOLIDAY', 'public calendar must show newly configured holiday');
  const adjusted = ok(await call('POST', '/api/admin/holidays', { date: holidayDate, dayType: 'ADJUSTED_WORKDAY', holidayName: '', description: '自动化验收：临时调休上班' }, admin.token), 'POST admin upsert same date ADJUSTED_WORKDAY');
  assert(adjusted.dayType === 'ADJUSTED_WORKDAY' && adjusted.holidayName === '', 'upsert updates existing date');
  month2028 = ok(await call('GET', '/api/calendar?year=2028&month=1'), 'GET public calendar after holiday update');
  assert(month2028.days.find(d => d.date === holidayDate)?.dayType === 'ADJUSTED_WORKDAY', 'calendar must reflect updated day type');
  expectStatus(await call('POST', '/api/admin/holidays', { date: '2028-01-03', dayType: 'HOLIDAY', holidayName: '' }, admin.token), 400, 'HOLIDAY requires a name');
  expectStatus(await call('GET', '/api/admin/holidays?from=2029-01-01&to=2028-01-01', undefined, admin.token), 400, 'reversed holiday query range rejected');
  ok(await call('DELETE', `/api/admin/holidays/${holidayDate}`, undefined, admin.token), 'DELETE admin holiday');
  holidays = ok(await call('GET', '/api/admin/holidays?from=2028-01-01&to=2028-01-07', undefined, admin.token), 'GET admin holidays after delete');
  assert(!holidays.some(h => h.calendarDate === holidayDate), 'deleted holiday absent');
  month2028 = ok(await call('GET', '/api/calendar?year=2028&month=1'), 'GET public calendar after delete');
  assert(month2028.days.find(d => d.date === holidayDate)?.dayType === 'WEEKEND', 'after delete 2028-01-02 falls back to derived WEEKEND');
  expectStatus(await call('DELETE', `/api/admin/holidays/${holidayDate}`, undefined, admin.token), 404, 'deleting absent explicit holiday rejected');

  expectStatus(await call('GET', '/api/admin/overview', undefined, admin.token), 200, 'final admin overview');
  console.log(`\nALL ${checks} CHECKS PASSED`);
  for (const note of notes) console.log('NOTE', note);
} catch (err) {
  console.error('\nSMOKE FAILED after', checks, 'checks:', err.stack || err.message);
  process.exit(1);
}
