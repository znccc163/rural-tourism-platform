const app = getApp()

function getBaseUrl() {
  return (app && app.globalData && app.globalData.baseUrl) || 'http://127.0.0.1:8080'
}

function resolveImg(url) {
  if (!url) return ''
  if (url.startsWith('http://') || url.startsWith('https://')) return url
  return getBaseUrl() + url
}

function request(options) {
  const token = wx.getStorageSync('token') || ''
  return new Promise((resolve, reject) => {
    wx.request({
      url: getBaseUrl() + options.url,
      method: options.method || 'GET',
      data: options.data || {},
      timeout: options.timeout || 10000,
      header: Object.assign(
        { 'Content-Type': 'application/json' },
        token ? { Authorization: 'Bearer ' + token } : {},
        options.header || {}
      ),
      success(res) {
        const body = res.data
        if (body && body.code === 200) {
          resolve(body.data)
          return
        }
        if (body && body.code === 401) {
          wx.removeStorageSync('token')
          wx.removeStorageSync('user')
          if (!options.silentAuth) {
            wx.showToast({ title: body.message || '请先登录', icon: 'none' })
            setTimeout(() => {
              wx.navigateTo({ url: '/pages/login/login' })
            }, 600)
          }
          reject(body)
          return
        }
        const msg = (body && body.message) || '请求失败，请检查后端是否启动'
        wx.showToast({ title: msg, icon: 'none' })
        reject(body)
      },
      fail(err) {
        wx.showToast({ title: '无法连接后端服务(8080)', icon: 'none' })
        reject(err)
      }
    })
  })
}

module.exports = {
  request,
  resolveImg,
  getBaseUrl
}
