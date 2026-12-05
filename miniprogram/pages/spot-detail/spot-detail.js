const { request, resolveImg } = require('../../utils/request')

Page({
  data: {
    spotId: null,
    spot: null,
    schedules: [],
    dateGroups: [],
    activeDate: '',
    currentDateSchedules: [],
    reviews: [],
    favorited: false,
    selectedScheduleId: null,
    visitorCount: 1,
    totalPriceText: '免费预约',
    contactName: '',
    contactPhone: '',
    remark: '',
    submitting: false,
    idempotencyKey: ''
  },

  onLoad(options) {
    const user = wx.getStorageSync('user')
    this.setData({
      spotId: options.id,
      contactName: (user && user.nickname) || '',
      contactPhone: (user && user.phone) || ''
    })
    this.loadDetail()
  },

  loadDetail() {
    Promise.all([
      request({ url: '/api/mp/spots/' + this.data.spotId }),
      request({ url: '/api/mp/spots/' + this.data.spotId + '/reviews' }).catch(() => [])
    ]).then((pair) => {
      const data = pair[0]
      const reviews = pair[1] || []
      const spot = Object.assign({}, data.spot, {
        fullCoverImg: resolveImg(data.spot.coverImg)
      })
      const schedules = data.schedules || []
      const mapByDate = {}
      schedules.forEach(s => {
        if (!mapByDate[s.playDate]) mapByDate[s.playDate] = []
        mapByDate[s.playDate].push(s)
      })
      const dateGroups = Object.keys(mapByDate).map(date => ({ date, items: mapByDate[date] }))
      const activeDate = dateGroups.length ? dateGroups[0].date : ''
      const currentDateSchedules = activeDate ? mapByDate[activeDate] : []
      const firstAvail = currentDateSchedules.find(s => s.remainCount > 0)

      this.setData({
        spot,
        schedules,
        dateGroups,
        activeDate,
        currentDateSchedules,
        reviews,
        favorited: !!data.favorited,
        selectedScheduleId: firstAvail ? firstAvail.id : null
      }, () => this.refreshTotalPrice())
    }).catch(() => {})
  },

  selectDate(e) {
    const date = e.currentTarget.dataset.date
    const group = this.data.dateGroups.find(g => g.date === date)
    const items = group ? group.items : []
    const firstAvail = items.find(s => s.remainCount > 0)
    this.setData({
      activeDate: date,
      currentDateSchedules: items,
      selectedScheduleId: firstAvail ? firstAvail.id : null
    })
  },

  refreshTotalPrice() {
    const spot = this.data.spot
    if (!spot || !spot.price || Number(spot.price) <= 0) {
      this.setData({ totalPriceText: '免费预约' })
      return
    }
    const sum = (Number(spot.price) * this.data.visitorCount).toFixed(2)
    this.setData({ totalPriceText: '¥' + sum })
  },

  openNavigation() {
    const spot = this.data.spot
    if (!spot) return
    wx.openLocation({
      latitude: Number(spot.latitude || 30.259244),
      longitude: Number(spot.longitude || 120.129021),
      name: spot.name,
      address: spot.address,
      scale: 15
    })
  },

  callPhone() {
    if (this.data.spot && this.data.spot.phone) {
      wx.makePhoneCall({ phoneNumber: this.data.spot.phone })
    }
  },

  selectSchedule(e) {
    const { id, remain } = e.currentTarget.dataset
    if (remain <= 0) {
      wx.showToast({ title: '该时段已约满', icon: 'none' })
      return
    }
    this.setData({ selectedScheduleId: id, idempotencyKey: '' })
  },

  changeCount(e) {
    const delta = Number(e.currentTarget.dataset.delta)
    const next = Math.max(1, Math.min(10, this.data.visitorCount + delta))
    this.setData({ visitorCount: next, idempotencyKey: '' }, () => this.refreshTotalPrice())
  },

  onInput(e) {
    const key = e.currentTarget.dataset.key
    this.setData({ [key]: e.detail.value, idempotencyKey: '' })
  },

  toggleFavorite() {
    request({
      url: '/api/mp/favorites/' + this.data.spotId,
      method: 'POST'
    }).then((res) => {
      this.setData({ favorited: res.favorited })
      wx.showToast({ title: res.favorited ? '已加入收藏' : '已取消收藏', icon: 'none' })
    }).catch(() => {})
  },

  submitBooking() {
    if (this.data.submitting) return
    const { selectedScheduleId, visitorCount, contactName, contactPhone, remark } = this.data
    if (!selectedScheduleId) {
      wx.showToast({ title: '请先选择可预约时段', icon: 'none' })
      return
    }
    if (!contactName.trim() || !/^1[3-9]\d{9}$/.test(contactPhone.trim())) {
      wx.showToast({ title: '请填写正确的联系人姓名和11位手机号', icon: 'none' })
      return
    }
    const idemKey = this.data.idempotencyKey || ('mp-' + Date.now() + '-' + Math.random().toString(36).slice(2, 10))
    this.setData({ submitting: true, idempotencyKey: idemKey })
    request({
      url: '/api/mp/bookings',
      method: 'POST',
      header: { 'X-Idempotency-Key': idemKey },
      data: {
        scheduleId: selectedScheduleId,
        visitorCount,
        contactName: contactName.trim(),
        contactPhone: contactPhone.trim(),
        remark: remark.trim()
      }
    }).then((order) => {
      this.setData({ idempotencyKey: '' })
      wx.showToast({ title: '预约成功！', icon: 'success' })
      setTimeout(() => {
        wx.navigateTo({ url: '/pages/order-detail/order-detail?id=' + order.id })
      }, 600)
    }).catch(() => {}).finally(() => {
      this.setData({ submitting: false })
    })
  }
})
