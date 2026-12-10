/*
 * 切换 App 的服务器地址（MyApi.BASE_URL）并自动探测热点模式下的电脑局域网 IP。
 * 由 start-usb.bat / start-lan.bat 调用，不单独使用。
 */
const os = require('os');
const fs = require('fs');
const path = require('path');

const mode = (process.argv[2] || '').toLowerCase();
let url;

if (mode === 'usb') {
    url = 'http://127.0.0.1:8081/';
} else if (mode === 'lan') {
    const nets = os.networkInterfaces();
    let ip = null;
    // 优先 10.x / 192.168.x，跳过回环、WSL 虚拟网卡、蓝牙网段
    for (const name of Object.keys(nets)) {
        for (const net of nets[name] || []) {
            if (net.family === 'IPv4' && !net.internal && /^(10\.|192\.168\.)/.test(net.address)) {
                ip = net.address;
                break;
            }
        }
        if (ip) break;
    }
    if (!ip) {
        console.error('[ERROR] No LAN IPv4 found (10.x / 192.168.x). Is the PC connected to the phone hotspot?');
        process.exit(1);
    }
    url = 'http://' + ip + ':8081/';
} else {
    console.error('Usage: node switch-mode.js <usb|lan>');
    process.exit(1);
}

const file = path.join(__dirname, '..', 'app', 'src', 'main', 'java', 'com', 'lqr', 'wechat', 'api', 'MyApi.java');
let text = fs.readFileSync(file, 'utf8');
const re = /(public static final String BASE_URL = ")[^"]*(";)/;
if (!re.test(text)) {
    console.error('[ERROR] BASE_URL declaration not found in MyApi.java.');
    process.exit(1);
}
text = text.replace(re, '$1' + url + '$2');
fs.writeFileSync(file, text, 'utf8');
console.log('BASE_URL = ' + url);
