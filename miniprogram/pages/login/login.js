const { request } = require('../../utils/request')

Page({
  data: {
    mode: 'login',
    username: 'zhangsan',
    password: '',
    nickname: '',
    phone: ''
  },

  switchMode(e) {
    this.setData({ mode: e.currentTarget.dataset.mode })
  },

  onInput(e) {
    const key = e.currentTarget.dataset.key
    this.setData({ [key]: e.detail.value })
  },

  onSubmit() {
    const { mode, username, password, nickname, phone } = this.data
    if (!username.trim() || !password.trim()) {
      wx.showToast({ title: '请填写账号和密码', icon: 'none' })
      return
    }
    let flow = Promise.resolve()
    if (mode === 'register') {
      if (!nickname.trim()) {
        wx.showToast({ title: '请填写昵称', icon: 'none' })
        return
      }
      flow = request({
        url: '/api/auth/register',
        method: 'POST',
        data: { username, password, nickname, phone }
      })
    }
    flow.then(() => request({
      url: '/api/auth/login',
      method: 'POST',
      data: { username, password }
    })).then((res) => {
      wx.setStorageSync('token', res.token)
      wx.setStorageSync('user', res.user)
      wx.showToast({ title: '登录成功', icon: 'success' })
      setTimeout(() => {
        wx.switchTab({ url: '/pages/home/home' })
      }, 500)
    }).catch(() => {})
  }
})
