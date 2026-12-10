/*
 * 本地 mock 后端：模拟 SealTalk 的账号 + 好友 + 文字聊天。
 *
 * 已实现：
 *   - 注册/登录/验证码（验证码固定 123456）
 *   - 好友：按手机号搜索、发好友请求、同意、好友关系列表
 *   - 文字聊天：发文字消息、拉历史消息、会话列表（轮询刷新用）
 *
 * 会话：登录成功后通过 Set-Cookie 记录当前用户（uid=手机号），
 *       好友/消息接口据此判断"我是谁"。
 *
 * 数据持久化：注册账号 + 好友关系 + 消息都存到 data.json，重启不丢。
 *
 * 用法：
 *   node mock-server/server.js
 *   adb reverse tcp:8081 tcp:8081
 *
 * 预置演示账号：13800138000 / 123456（昵称「演示用户」）。
 */
const http = require('http');
const fs = require('fs');
const path = require('path');
// handleGet/handlePost 的参数也叫 path，文件操作统一用 fsPath 避免被遮蔽
const fsPath = require('path');

const PORT = 8081;
const FIXED_CODE = '123456';
const DATA_FILE = path.join(__dirname, 'data.json');

// ============ 持久化状态 ============
let db = {
    users: {},            // phone -> { id, password, nickname, balance }
    friendships: [],      // { a, b, status(10=待验证,20=已加好友), message, updatedAt }
    messages: [],         // { id, fromId, toId, content, sentTime }
    groups: {},           // groupId -> { id, name, members:[phone], creator: phone }
    redPackets: {},       // id -> { id, senderPhone, toId, perAmount, count, remainingCount, message, opened:{phone:amount} }
    readMarks: {},        // phone -> { peerId(phone 或 group_x): lastReadMessageId }，用于未读数
};
let nextMessageId = 1;
let nextGroupId = 1;
let nextRedPacketId = 1;

// 图片存储：base64 落盘到 images/ 目录（不放 data.json，避免它膨胀），
// 服务重启后从磁盘恢复，头像/图片不会再丢。
const IMAGE_DIR = path.join(__dirname, 'images');
const images = {};  // id -> base64 string
let nextImageId = 1;

const pendingCodes = {};       // phone -> code（不持久化）
const verificationTokens = {}; // token -> phone（不持久化）

function loadData() {
    try {
        if (fs.existsSync(DATA_FILE)) {
            const data = JSON.parse(fs.readFileSync(DATA_FILE, 'utf8'));
            if (data.users) db.users = data.users;
            if (data.friendships) db.friendships = data.friendships;
            if (data.messages) db.messages = data.messages;
            if (data.groups) db.groups = data.groups;
            if (data.redPackets) db.redPackets = data.redPackets;
            if (data.readMarks) db.readMarks = data.readMarks;
            if (data.nextMessageId) nextMessageId = data.nextMessageId;
            if (data.nextGroupId) nextGroupId = data.nextGroupId;
            if (data.nextRedPacketId) nextRedPacketId = data.nextRedPacketId;
        }
    } catch (e) {
        console.error('[mock] 读取 data.json 失败:', e.message);
    }
    // 确保每个用户都有余额/签名/性别/地区/头像字段
    for (const phone in db.users) {
        const u = db.users[phone];
        if (typeof u.balance !== 'number') u.balance = 1000;
        if (u.signature === undefined) u.signature = '';
        if (u.gender === undefined) u.gender = '保密';
        if (u.region === undefined) u.region = '中国';
        if (u.portraitUri === undefined) u.portraitUri = '';
    }
}

function saveData() {
    try {
        db.nextMessageId = nextMessageId;
        db.nextGroupId = nextGroupId;
        db.nextRedPacketId = nextRedPacketId;
        fs.writeFileSync(DATA_FILE, JSON.stringify(db, null, 2));
    } catch (e) {
        console.error('[mock] 写入 data.json 失败:', e.message);
    }
}

// 从磁盘恢复已上传的图片（base64 文本）
function loadImages() {
    try {
        if (!fs.existsSync(IMAGE_DIR)) {
            fs.mkdirSync(IMAGE_DIR, { recursive: true });
            return;
        }
        for (const file of fs.readdirSync(IMAGE_DIR)) {
            if (!/^img_\d+\.jpg$/.test(file)) continue;
            const id = file.slice(0, -4);
            images[id] = fs.readFileSync(fsPath.join(IMAGE_DIR, file), 'utf8');
            const n = parseInt(id.slice(4), 10);
            if (n >= nextImageId) nextImageId = n + 1;
        }
        // data.json 里可能还引用着已经丢失的图片（服务曾把图片只存内存）。
        // 把这些编号也算进去，避免新上传复用了旧头像的 id 导致串图。
        if (fs.existsSync(DATA_FILE)) {
            const raw = fs.readFileSync(DATA_FILE, 'utf8');
            const re = /\/image\/img_(\d+)/g;
            let m;
            while ((m = re.exec(raw)) !== null) {
                const n = parseInt(m[1], 10);
                if (n >= nextImageId) nextImageId = n + 1;
            }
        }
    } catch (e) {
        console.error('[mock] 读取图片目录失败:', e.message);
    }
}

loadData();
loadImages();
// 确保演示账号存在
if (!db.users['13800138000']) {
    db.users['13800138000'] = { id: 'mock_13800138000', password: '123456', nickname: '演示用户', balance: 1000 };
    saveData();
}

// ============ 工具 ============
function sendJson(res, code, body, headers) {
    const h = Object.assign({ 'Content-Type': 'application/json; charset=utf-8' }, headers || {});
    let text = JSON.stringify(body);
    // 图片 URL 动态改写为本次请求的 host:无论用 127.0.0.1(USB)还是局域网 IP 访问,
    // 返回的头像/图片地址都指向同一来源,换网络不用改 data.json。
    const host = res._reqHost;
    if (host) {
        text = text.replace(/https?:\/\/[^\/"]+:8081\/image\//g, 'http://' + host + '/image/');
    }
    res.writeHead(code, h);
    res.end(text);
}

function ok(res, result, headers) {
    sendJson(res, 200, { code: 200, result: result }, headers);
}

function fail(res, code) {
    sendJson(res, 200, { code: code, result: null });
}

function readBody(req, callback) {
    let data = '';
    req.on('data', chunk => { data += chunk; });
    req.on('end', () => {
        try {
            callback(data ? JSON.parse(data) : {});
        } catch (e) {
            callback({});
        }
    });
}

function currentPhone(req) {
    const cookie = req.headers.cookie || '';
    const m = cookie.match(/(?:^|;\s*)uid=([^;]+)/);
    return m ? decodeURIComponent(m[1]) : null;
}

// 把 App 传的 id（形如 mock_<phone>）统一转成手机号
function phoneOf(idOrPhone) {
    const s = idOrPhone || '';
    return s.startsWith('mock_') ? s.slice(5) : s;
}

// 把手机号/群 id 转成 App 用的 id
function idOf(phoneOrGroupId) {
    const s = phoneOrGroupId || '';
    return s.startsWith('group_') ? s : 'mock_' + s;
}

function userInfoOf(phone) {
    const u = db.users[phone];
    return u ? {
        id: u.id,
        nickname: u.nickname,
        portraitUri: u.portraitUri || '',
        signature: u.signature || '',
        gender: u.gender || '保密',
        region: u.region || '中国',
    } : null;
}

// 把一条 friendship 记录转成"某个用户视角"的响应项
function relationshipView(fs, viewerPhone) {
    const isSender = fs.a === viewerPhone;
    const otherPhone = isSender ? fs.b : fs.a;
    const other = userInfoOf(otherPhone);
    if (!other) return null;
    let status = fs.status;
    if (fs.status === 10) {
        status = isSender ? 10 : 11; // 10=我发起的, 11=别人发来的
    }
    return {
        displayName: other.nickname,
        message: fs.message || '',
        status: status,
        updatedAt: fs.updatedAt,
        user: other,
    };
}

// ============ GET ============
function handleGet(req, res, path, query) {
    // 余额
    if (path === '/wallet/balance') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const balance = db.users[me] ? (db.users[me].balance || 0) : 0;
        return ok(res, { balance: balance });
    }

    // 红包状态（用于显示"已抢光/已抢过"）
    let rp = path.match(/^\/redpacket\/([^/]+)$/);
    if (rp) {
        const me = currentPhone(req);
        const p = db.redPackets[rp[1]];
        if (!p) return fail(res, 1004);
        const myAmount = p.opened[me];
        return ok(res, {
            id: p.id,
            senderPhone: p.senderPhone,
            message: p.message,
            perAmount: p.perAmount,
            remainingCount: p.remainingCount,
            opened: myAmount !== undefined,
            myAmount: myAmount !== undefined ? myAmount : null,
        });
    }

    // 按手机号搜索用户：/user/find/{region}/{phone}
    let m = path.match(/^\/user\/find\/[^/]+\/([^/]+)$/);
    if (m) {
        const phone = decodeURIComponent(m[1]);
        const u = userInfoOf(phone);
        if (u) return ok(res, u);
        return fail(res, 1004); // 用户不存在
    }

    // 群列表
    if (path === '/user/groups') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const list = [];
        for (const gid in db.groups) {
            const g = db.groups[gid];
            if (g.members.indexOf(me) >= 0) {
                list.push({
                    role: g.creator === me ? 0 : 1,
                    group: { id: g.id, name: g.name, portraitUri: '', creatorId: idOf(g.creator), memberCount: g.members.length }
                });
            }
        }
        return ok(res, list);
    }
    if (path === '/user/blacklist') return ok(res, []);
    if (path === '/misc/demo_square') return ok(res, []);
    if (path === '/misc/client_version') return ok(res, {});
    if (path === '/user/get_image_token') return ok(res, { token: '', domain: '', bucket: '' });
    if (path === '/user/sync/0') return ok(res, { version: 0, users: [], groups: [] });

    // 好友关系列表
    if (path === '/friendship/all') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const list = db.friendships
            .filter(fs => fs.a === me || fs.b === me)
            .map(fs => relationshipView(fs, me))
            .filter(Boolean);
        return ok(res, list);
    }

    // 群成员列表：/group/{id}/members
    m = path.match(/^\/group\/([^/]+)\/members$/);
    if (m) {
        const g = db.groups[m[1]];
        if (!g) return fail(res, 1004);
        const list = g.members.map(phone => ({
            displayName: '',
            role: phone === g.creator ? 0 : 1,
            createdAt: new Date().toISOString(),
            user: userInfoOf(phone) || { id: idOf(phone), nickname: phone, portraitUri: '' }
        }));
        return ok(res, list);
    }

    // 单个群信息 /group/{id}
    m = path.match(/^\/group\/([^/]+)$/);
    if (m) {
        const g = db.groups[m[1]];
        if (!g) return fail(res, 1004);
        return ok(res, { id: g.id, name: g.name, portraitUri: '', creatorId: idOf(g.creator), memberCount: g.members.length });
    }

    // 单个用户信息 /user/{id}
    m = path.match(/^\/user\/([^/]+)$/);
    if (m) {
        const id = m[1];
        const phone = id.startsWith('mock_') ? id.slice(5) : '';
        const u = phone ? userInfoOf(phone) : null;
        return ok(res, u || { id: id, nickname: 'Mock用户', portraitUri: '' });
    }

    // 拉取历史消息：/message/history?toId=xxx（toId 是好友 id 或群 id）
    if (path === '/message/history') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const rawToId = query.get('toId') || '';
        const isGroup = rawToId.startsWith('group_');
        const toPhone = phoneOf(rawToId);
        const list = db.messages
            .filter(msg => isGroup
                ? (msg.toId === toPhone)
                : ((msg.fromId === me && msg.toId === toPhone) || (msg.fromId === toPhone && msg.toId === me)))
            // 删除是"仅自己不可见"：按用户隐藏，不影响对方
            .filter(msg => !(msg.deletedBy && msg.deletedBy.indexOf(me) >= 0))
            .sort((a, b) => a.id - b.id)
            .map(msg => ({
                id: msg.id,
                fromId: idOf(msg.fromId),
                toId: idOf(msg.toId),
                type: msg.recalled ? 'recall' : (msg.type || 'text'),
                recalled: !!msg.recalled,
                content: msg.content,
                lat: msg.lat,
                lng: msg.lng,
                poi: msg.poi,
                imgUrl: msg.imgUrl,
                redPacketId: msg.redPacketId,
                operatorId: msg.recalledBy ? idOf(msg.recalledBy) : '',
                recallTime: msg.recallTime || 0,
                sentTime: msg.sentTime,
            }));
        return ok(res, list);
    }

    // 会话列表：/conversation/list（单聊 + 群聊）
    if (path === '/conversation/list') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const map = {};
        for (const msg of db.messages) {
            // 删除是"仅自己不可见"：会话列表也要跳过自己删掉的消息
            if (msg.deletedBy && msg.deletedBy.indexOf(me) >= 0) continue;
            let other = null;
            if (msg.toId.startsWith('group_')) {
                const g = db.groups[msg.toId];
                if (!g || g.members.indexOf(me) < 0) continue;
                other = msg.toId;
            } else {
                if (msg.fromId !== me && msg.toId !== me) continue;
                other = msg.fromId === me ? msg.toId : msg.fromId;
            }
            if (!map[other]) {
                map[other] = { targetId: idOf(other), lastContent: '', sentTime: 0, messageId: 0, unread: 0 };
            }
            // 最后一条消息内容/时间
            if (msg.id > map[other].messageId) {
                let lastContent = msg.content;
                if (msg.recalled) {
                    const recalledByPhone = String(msg.recalledBy || '').replace(/^mock_/, '');
                    const who = msg.recalledBy === me ? '你' : (userInfoOf(recalledByPhone).nickname || '对方');
                    lastContent = who + '撤回了一条消息';
                } else if (msg.type === 'location') lastContent = '[位置]';
                else if (msg.type === 'image') lastContent = '[图片]';
                else if (msg.type === 'redpacket') lastContent = '[红包]';
                map[other].lastContent = lastContent;
                map[other].sentTime = msg.sentTime;
                map[other].messageId = msg.id;
            }
            // 未读：别人发的、且 id 大于我对该会话的已读水位
            if (msg.fromId !== me) {
                const readId = (db.readMarks[me] && db.readMarks[me][other]) || 0;
                if (msg.id > readId) map[other].unread++;
            }
        }
        const list = Object.values(map).sort((a, b) => b.messageId - a.messageId);
        return ok(res, list);
    }

    return ok(res, {});
}

// ============ POST ============
function handlePost(req, res, path, body) {
    const phone = body.phone;
    const code = body.code;
    const password = body.password;
    const nickname = body.nickname;
    const verification_token = body.verification_token;

    if (path === '/user/check_phone_available') {
        if (db.users[phone]) return fail(res, 1000);
        return ok(res, true);
    }

    if (path === '/user/send_code') {
        pendingCodes[phone] = FIXED_CODE;
        console.log(`[mock] 验证码已"发送"到 ${phone}，验证码 = ${FIXED_CODE}`);
        return ok(res, {});
    }

    if (path === '/user/verify_code') {
        if (pendingCodes[phone] && pendingCodes[phone] === code) {
            const token = 'tok_' + phone;
            verificationTokens[token] = phone;
            delete pendingCodes[phone];
            return ok(res, { verification_token: token });
        }
        return fail(res, 1001);
    }

    if (path === '/user/register') {
        const p = verificationTokens[verification_token];
        if (!p) return fail(res, 1001);
        db.users[p] = { id: 'mock_' + p, password: password, nickname: nickname, balance: 1000 };
        delete verificationTokens[verification_token];
        saveData();
        console.log(`[mock] 注册成功: ${p}（${nickname}）`);
        return ok(res, { id: 'mock_' + p });
    }

    if (path === '/user/login') {
        const u = db.users[phone];
        if (u && u.password === password) {
            console.log(`[mock] 登录成功: ${phone}`);
            // 用 cookie 记录当前用户（Max-Age 30 天，保证 App 重启后仍能识别）
            return ok(res, { id: u.id, token: 'mock-rong-token' },
                { 'Set-Cookie': 'uid=' + encodeURIComponent(phone) + '; Path=/; Max-Age=2592000' });
        }
        console.log(`[mock] 登录失败: ${phone}（账号或密码错误）`);
        return fail(res, 1002);
    }

    // 发好友请求
    if (path === '/friendship/invite') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const friendId = body.friendId || '';
        const targetPhone = friendId.startsWith('mock_') ? friendId.slice(5) : friendId;
        if (!db.users[targetPhone]) return fail(res, 1004);
        if (me === targetPhone) return fail(res, 1005);
        // 已存在关系则不再重复
        const exists = db.friendships.some(fs => (fs.a === me && fs.b === targetPhone) || (fs.a === targetPhone && fs.b === me));
        if (!exists) {
            db.friendships.push({ a: me, b: targetPhone, status: 10, message: body.message || '', updatedAt: new Date().toISOString() });
            saveData();
        }
        console.log(`[mock] ${me} 请求添加 ${targetPhone} 为好友`);
        return ok(res, {});
    }

    // 同意好友请求
    if (path === '/friendship/agree') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const friendId = body.friendId || '';
        const targetPhone = friendId.startsWith('mock_') ? friendId.slice(5) : friendId;
        const fs = db.friendships.find(f => (f.a === targetPhone && f.b === me) || (f.a === me && f.b === targetPhone));
        if (!fs) return fail(res, 1004);
        fs.status = 20;
        fs.updatedAt = new Date().toISOString();
        saveData();
        console.log(`[mock] ${me} 与 ${targetPhone} 成为好友`);
        return ok(res, {});
    }

    // 创建群聊
    if (path === '/group/create') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const name = body.name || '群聊';
        const memberIds = body.memberIds || [];
        const members = [me];
        for (const mid of memberIds) {
            const p = phoneOf(mid);
            if (p && p !== me && members.indexOf(p) < 0 && db.users[p]) {
                members.push(p);
            }
        }
        const groupId = 'group_' + (nextGroupId++);
        db.groups[groupId] = { id: groupId, name: name, members: members, creator: me };
        saveData();
        console.log(`[mock] ${me} 创建群聊 ${name}（${members.length}人）`);
        return ok(res, { id: groupId });
    }

    // 上传图片（base64）
    if (path === '/image/upload') {
        const base64 = body.base64 || '';
        if (!base64) return fail(res, 1006);
        const id = 'img_' + (nextImageId++);
        images[id] = base64;
        try {
            if (!fs.existsSync(IMAGE_DIR)) fs.mkdirSync(IMAGE_DIR, { recursive: true });
            fs.writeFileSync(fsPath.join(IMAGE_DIR, id + '.jpg'), base64, 'utf8');
        } catch (e) {
            console.error('[mock] 保存图片失败:', e.message);
        }
        console.log(`[mock] 上传图片 ${id}（约 ${Math.round(base64.length * 3 / 4 / 1024)}KB）`);
        return ok(res, { url: 'http://' + (req.headers.host || '127.0.0.1:8081') + '/image/' + id });
    }

    // 更新个人信息（签名/性别/地区）
    if (path === '/user/update_profile') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const u = db.users[me];
        if (!u) return fail(res, 1004);
        if (body.signature !== undefined) u.signature = body.signature;
        if (body.gender !== undefined) u.gender = body.gender;
        if (body.region !== undefined) u.region = body.region;
        saveData();
        console.log(`[mock] ${me} 更新个人信息：签名=${u.signature} 性别=${u.gender} 地区=${u.region}`);
        return ok(res, {});
    }

    // 设置头像
    if (path === '/user/set_portrait_uri') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const u = db.users[me];
        if (!u) return fail(res, 1004);
        u.portraitUri = body.portraitUri || '';
        saveData();
        console.log(`[mock] ${me} 更新头像：${u.portraitUri}`);
        return ok(res, {});
    }

    // 发红包（普通红包：每人固定金额）
    if (path === '/redpacket/send') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const amount = Number(body.amount) || 0;
        const count = Math.max(1, Number(body.count) || 1);
        const message = body.message || '';
        if (amount <= 0) return fail(res, 1006);
        const total = amount * count;
        if ((db.users[me].balance || 0) < total) return fail(res, 1007); // 余额不足
        db.users[me].balance -= total;
        const id = 'rp_' + (nextRedPacketId++);
        db.redPackets[id] = {
            id: id,
            senderPhone: me,
            toId: phoneOf(body.toId),
            perAmount: amount,
            count: count,
            remainingCount: count,
            message: message,
            opened: {},
        };
        saveData();
        console.log(`[mock] ${me} 发红包 ${id}：${amount}元 x ${count}个（共${total}元）`);
        return ok(res, { id: id });
    }

    // 拆红包
    if (path === '/redpacket/open') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const rp = db.redPackets[body.redPacketId];
        if (!rp) return fail(res, 1004);
        if (rp.opened[me] !== undefined) return fail(res, 1008); // 已抢过
        if (rp.remainingCount <= 0) return fail(res, 1009); // 已抢光
        rp.remainingCount--;
        rp.opened[me] = rp.perAmount;
        db.users[me].balance = (db.users[me].balance || 0) + rp.perAmount;
        saveData();
        console.log(`[mock] ${me} 拆红包 ${rp.id}：+${rp.perAmount}元`);
        return ok(res, { amount: rp.perAmount, remainCount: rp.remainingCount });
    }

    // 充值（测试用，模拟有钱）
    if (path === '/wallet/recharge') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const amount = Number(body.amount) || 0;
        db.users[me].balance = (db.users[me].balance || 0) + amount;
        saveData();
        console.log(`[mock] ${me} 充值 +${amount}元，余额 ${db.users[me].balance}`);
        return ok(res, { balance: db.users[me].balance });
    }

    // 发消息（文字 / 位置）
    if (path === '/message/send') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const toPhone = phoneOf(body.toId);
        const type = body.type || 'text';
        const msg = {
            id: nextMessageId++,
            fromId: me,
            toId: toPhone,
            type: type,
            content: body.content || '',
            lat: body.lat,
            lng: body.lng,
            poi: body.poi || '',
            imgUrl: body.imgUrl || '',
            redPacketId: body.redPacketId || '',
            sentTime: Date.now(),
        };
        db.messages.push(msg);
        saveData();
        return ok(res, {
            id: msg.id,
            fromId: idOf(msg.fromId),
            toId: idOf(msg.toId),
            type: msg.type,
            content: msg.content,
            lat: msg.lat,
            lng: msg.lng,
            poi: msg.poi,
            imgUrl: msg.imgUrl,
            redPacketId: msg.redPacketId,
            sentTime: msg.sentTime,
        });
    }

    // 标记会话已读：把当前用户对该会话的已读水位推到最新消息 id
    if (path === '/message/mark_read') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const peerId = phoneOf(body.toId || '');
        if (!peerId) return fail(res, 1006);
        let maxId = 0;
        for (const msg of db.messages) {
            const isGroup = peerId.startsWith('group_');
            const match = isGroup
                ? (msg.toId === peerId)
                : ((msg.fromId === me && msg.toId === peerId) || (msg.fromId === peerId && msg.toId === me));
            if (match && msg.id > maxId) maxId = msg.id;
        }
        if (!db.readMarks[me]) db.readMarks[me] = {};
        // 只前进不后退
        if (maxId > (db.readMarks[me][peerId] || 0)) {
            db.readMarks[me][peerId] = maxId;
            saveData();
        }
        return ok(res, {});
    }

    // 撤回消息：双方都看到"XX撤回了一条消息"（原消息不真删，标记为 recall）
    if (path === '/message/recall') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const msg = db.messages.find(m => m.id === Number(body.messageId));
        if (!msg) return fail(res, 1004);
        // 只能撤回自己发的
        if (msg.fromId !== me) return fail(res, 1005);
        if (msg.recalled) return fail(res, 1010); // 已撤回
        msg.recalled = true;
        msg.recalledBy = me;
        msg.recallTime = Date.now();
        saveData();
        console.log(`[mock] ${me} 撤回消息 ${msg.id}`);
        return ok(res, {});
    }

    // 删除消息：仅自己不可见，不影响对方（融云 deleteMessages 的语义）
    if (path === '/message/delete') {
        const me = currentPhone(req);
        if (!me) return fail(res, 401);
        const msg = db.messages.find(m => m.id === Number(body.messageId));
        if (!msg) return fail(res, 1004);
        if (!msg.deletedBy) msg.deletedBy = [];
        if (msg.deletedBy.indexOf(me) < 0) {
            msg.deletedBy.push(me);
            saveData();
        }
        console.log(`[mock] ${me} 删除消息 ${msg.id}（仅自己不可见）`);
        return ok(res, {});
    }

    return ok(res, {});
}

const server = http.createServer((req, res) => {
    const method = req.method;
    const url = new URL(req.url, 'http://localhost');
    const path = url.pathname;
    res._reqHost = req.headers.host || '127.0.0.1:8081';
    console.log(`[mock] ${method} ${path}`);

    // 图片回传（二进制，不走 JSON）
    if (method === 'GET' && path.startsWith('/image/')) {
        const id = path.slice('/image/'.length);
        let img = images[id];
        // 内存没有则从磁盘补读（防御路径穿越：只允许 img_数字）
        if (!img && /^img_\d+$/.test(id)) {
            const file = fsPath.join(IMAGE_DIR, id + '.jpg');
            if (fs.existsSync(file)) {
                img = fs.readFileSync(file, 'utf8');
                images[id] = img;
            }
        }
        if (img) {
            res.writeHead(200, { 'Content-Type': 'image/jpeg' });
            res.end(Buffer.from(img, 'base64'));
        } else {
            res.writeHead(404);
            res.end('not found');
        }
        return;
    }

    try {
        if (method === 'GET') {
            handleGet(req, res, path, url.searchParams);
        } else {
            readBody(req, body => handlePost(req, res, path, body));
        }
    } catch (e) {
        console.error('[mock] error:', e);
        sendJson(res, 500, { code: 500, result: null });
    }
});

server.listen(PORT, '0.0.0.0', () => {
    console.log(`Mock server running at http://0.0.0.0:${PORT}/  (局域网可访问)`);
    console.log(`账号数: ${Object.keys(db.users).length}，好友关系: ${db.friendships.length}，消息: ${db.messages.length}`);
    console.log(`数据文件: ${DATA_FILE}`);
    console.log(`预置演示账号: 13800138000 / 123456`);
});
