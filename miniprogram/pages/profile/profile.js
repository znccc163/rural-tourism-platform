const { request } = require('../../utils/request')

Page({
  data: {
    user: null,
    favorites: [],
    editing: false,
    editNickname: '',
    editPhone: ''
  },

  onShow() {
    const user = wx.getStorageSync('user') || null
    this.setData({ user })
    if (user) {
      this.loadFavorites()
    } else {
      this.setData({ favorites: [], editing: false })
    }
  },

  loadFavorites() {
    request({ url: '/api/mp/favorites', silentAuth: true }).then((list) => {
      this.setData({ favorites: list || [] })
    }).catch(() => {})
  },

  openEdit() {
    const u = this.data.user
    this.setData({
      editing: true,
      editNickname: u.nickname || '',
      editPhone: u.phone || ''
    })
  },

  cancelEdit() {
    this.setData({ editing: false })
  },

  onEditInput(e) {
    this.setData({ [e.currentTarget.dataset.key]: e.detail.value })
  },

  saveProfile() {
    const { editNickname, editPhone } = this.data
    if (!editNickname.trim()) {
      wx.showToast({ title: '昵称不能为空', icon: 'none' })
      return
    }
    if (editPhone.trim() && !/^1[3-9]\d{9}$/.test(editPhone.trim())) {
      wx.showToast({ title: '手机号格式不正确', icon: 'none' })
      return
    }
    request({
      url: '/api/auth/me',
      method: 'PUT',
      data: { nickname: editNickname.trim(), phone: editPhone.trim() }
    }).then((updated) => {
      wx.setStorageSync('user', updated)
      this.setData({ user: updated, editing: false })
      wx.showToast({ title: '资料已更新', icon: 'success' })
    }).catch(() => {})
  },

  goSpot(e) {
    wx.navigateTo({ url: '/pages/spot-detail/spot-detail?id=' + e.currentTarget.dataset.id })
  },

  goLogin() {
    wx.navigateTo({ url: '/pages/login/login' })
  },

  logout() {
    wx.removeStorageSync('token')
    wx.removeStorageSync('user')
    this.setData({ user: null, favorites: [], editing: false })
    wx.showToast({ title: '已退出登录', icon: 'none' })
  }
})
