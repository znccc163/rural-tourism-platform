const { request } = require('../../utils/request')

Page({
  data: {
    centerLat: 30.259244,
    centerLng: 120.129021,
    markers: [],
    nearbyList: []
  },

  onLoad() {
    this.loadNearby(this.data.centerLat, this.data.centerLng)
  },

  locateMe() {
    wx.getLocation({
      type: 'gcj02',
      success: (res) => {
        this.setData({ centerLat: res.latitude, centerLng: res.longitude })
        this.loadNearby(res.latitude, res.longitude)
        wx.showToast({ title: '已按当前位置排序', icon: 'none' })
      },
      fail: () => {
        wx.showToast({ title: '使用默认中心点计算距离', icon: 'none' })
        this.loadNearby(this.data.centerLat, this.data.centerLng)
      }
    })
  },

  loadNearby(lat, lng) {
    request({ url: `/api/mp/spots/nearby?lat=${lat}&lng=${lng}` }).then((list) => {
      const nearbyList = (list || []).map(item => Object.assign({}, item, { spotId: item.spot.id }))
      const markers = nearbyList.map(item => ({
        id: item.spot.id,
        latitude: item.latitude,
        longitude: item.longitude,
        width: 28,
        height: 28,
        callout: {
          content: `${item.spot.name} (${item.distanceKm}km)`,
          color: '#1b4332',
          fontSize: 12,
          borderRadius: 8,
          bgColor: '#ffffff',
          padding: 6,
          display: 'ALWAYS'
        }
      }))
      this.setData({ nearbyList, markers })
    }).catch(() => {})
  },

  onMarkerTap(e) {
    const spotId = e.detail.markerId
    if (spotId) {
      wx.navigateTo({ url: '/pages/spot-detail/spot-detail?id=' + spotId })
    }
  },

  openNav(e) {
    const item = e.currentTarget.dataset.item
    wx.openLocation({
      latitude: Number(item.latitude),
      longitude: Number(item.longitude),
      name: item.spot.name,
      address: item.spot.address,
      scale: 15
    })
  },

  goDetail(e) {
    wx.navigateTo({ url: '/pages/spot-detail/spot-detail?id=' + e.currentTarget.dataset.id })
  }
})
