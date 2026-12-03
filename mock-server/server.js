/*
 * 本地 mock 后端：伪造 SealTalk(api.sealtalk.im) 的接口，让 App 能走通
 * 「获取验证码 → 注册 / 登录 → 进主界面」。
 *
 * 用法：
 *   node mock-server/server.js
 * 然后配合 adb reverse：
 *   adb reverse tcp:8080 tcp:8080
 * App 的 BASE_URL 已指向 http://127.0.0.1:8080/
 *
 * 注意：验证码接口不校验，随便填（如 123456）。真聊天/好友数据不存在。
 */
const http = require('http');

const PORT = 8080;
const MOCK_USER_ID = 'mockuser123';
const MOCK_TOKEN = 'mock-rong-token';

function sendJson(res, code, body) {
    res.writeHead(code, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify(body));
}

// 业务成功响应统一为 { code: 200, result: ... }
function ok(res, result) {
    sendJson(res, 200, { code: 200, result: result });
}

function handle(req, res) {
    const method = req.method;
    const url = new URL(req.url, 'http://localhost');
    const path = url.pathname;

    console.log(`[mock] ${method} ${path}`);

    // ---------- 认证流程 ----------
    if (method === 'POST' && path === '/user/check_phone_available') {
        return ok(res, false); // false = 手机号可用（未注册）
    }
    if (method === 'POST' && path === '/user/send_code') {
        return ok(res, {}); // SendCodeResponse 只有 code
    }
    if (method === 'POST' && path === '/user/verify_code') {
        return ok(res, { verification_token: 'mock-verification-token' });
    }
    if (method === 'POST' && path === '/user/register') {
        return ok(res, { id: MOCK_USER_ID });
    }
    if (method === 'POST' && path === '/user/login') {
        return ok(res, { id: MOCK_USER_ID, token: MOCK_TOKEN });
    }
    if (method === 'GET' && path === '/user/get_token') {
        return ok(res, { id: MOCK_USER_ID, token: MOCK_TOKEN });
    }

    // ---------- 主界面会用到的查询（返回空，避免 404 / 解析报错） ----------
    if (method === 'GET' && path === '/user/groups') return ok(res, []);
    if (method === 'GET' && path === '/friendship/all') return ok(res, []);
    if (method === 'GET' && path === '/user/blacklist') return ok(res, []);
    if (method === 'GET' && path === '/misc/demo_square') return ok(res, []);
    if (method === 'GET' && path === '/misc/client_version') return ok(res, {});
    if (method === 'GET' && path === '/user/get_image_token') return ok(res, { token: '', domain: '', bucket: '' });
    if (method === 'GET' && path === '/user/sync/0') return ok(res, { version: 0, users: [], groups: [] });

    // 单个用户信息（/user/{id}）：返回假昵称，避免 App 里 Uri.parse(null) 崩溃
    if (method === 'GET' && /^\/user\/[^/]+$/.test(path)) {
        return ok(res, { id: path.slice(6), nickname: 'Mock用户', portraitUri: '' });
    }

    // ---------- 兜底：一律返回空成功，避免任何接口 404 导致崩溃 ----------
    return ok(res, {});
}

const server = http.createServer((req, res) => {
    try {
        handle(req, res);
    } catch (e) {
        console.error('[mock] error:', e);
        sendJson(res, 500, { code: 500, result: null });
    }
});

server.listen(PORT, () => {
    console.log(`Mock server running at http://127.0.0.1:${PORT}/`);
});
