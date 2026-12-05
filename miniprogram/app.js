const DEVTOOLS_BASE_URL = 'http://127.0.0.1:8080'
// 真机调试/局域网预览时自动使用电脑无线网卡 IP（如后续切换 Wi-Fi 导致 IP 变动，改这里即可）
const LAN_BASE_URL = 'http://192.168.5.149:8080'

function detectBaseUrl() {
  try {
    const info = wx.getDeviceInfo ? wx.getDeviceInfo() : wx.getSystemInfoSync()
    if (info && info.platform === 'devtools') {
      return DEVTOOLS_BASE_URL
    }
  } catch (e) {}
  return LAN_BASE_URL
}

App({
  globalData: {
    baseUrl: detectBaseUrl()
  }
})
