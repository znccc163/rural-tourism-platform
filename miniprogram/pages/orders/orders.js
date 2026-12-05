const { request } = require('../../utils/request')

const STATUS_MAP = { 0: '待核销', 1: '已完成', 2: '已取消', 3: '已过期' }

Page({
  data: {
    loggedIn: false,
    activeStatus: null,
    list: []
  },

  onShow() {
    const token = wx.getStorageSync('token')
    this.setData({ loggedIn: !!token })
    if (token) {
      this.loadOrders()
    }
  },

  switchTab(e) {
    const status = e.currentTarget.dataset.status
    this.setData({ activeStatus: status === undefined ? null : status })
    if (this.data.loggedIn) this.loadOrders()
  },

  loadOrders() {
    const query = this.data.activeStatus !== null ? '?status=' + this.data.activeStatus : ''
    request({ url: '/api/mp/bookings' + query }).then((data) => {
      const list = (data || []).map(item => Object.assign({}, item, {
        orderId: item.order.id,
        statusText: STATUS_MAP[item.order.status] || '未知'
      }))
      this.setData({ list })
    }).catch(() => {})
  },

  cancelOrder(e) {
    const id = e.currentTarget.dataset.id
    wx.showModal({
      title: '确认取消预约？',
      content: '取消后预约名额将自动退回该时段库存。',
      success: (res) => {
        if (!res.confirm) return
        request({
          url: '/api/mp/bookings/' + id + '/cancel',
          method: 'POST',
          data: { reason: '行程变更，游客主动取消' }
        }).then(() => {
          wx.showToast({ title: '已取消并退回名额', icon: 'success' })
          this.loadOrders()
        }).catch(() => {})
      }
    })
  },

  goDetail(e) {
    wx.navigateTo({ url: '/pages/order-detail/order-detail?id=' + e.currentTarget.dataset.id })
  },

  goLogin() {
    wx.navigateTo({ url: '/pages/login/login' })
  }
})
