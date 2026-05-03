App({
  globalData: {
    userInfo: null,
    userId: null,
    openId: null,
    baseUrl: 'http://localhost:8080'
  },

  onLaunch: function () {
    this.checkLoginStatus()
  },

  checkLoginStatus: function () {
    const userId = wx.getStorageSync('userId')
    const openId = wx.getStorageSync('openId')
    const userInfo = wx.getStorageSync('userInfo')
    
    if (userId && openId) {
      this.globalData.userId = userId
      this.globalData.openId = openId
      this.globalData.userInfo = userInfo
    }
  },

  login: function () {
    const that = this
    return new Promise((resolve, reject) => {
      wx.login({
        success: (res) => {
          if (res.code) {
            const mockOpenId = 'mock_openid_' + Date.now()
            
            wx.getUserProfile({
              desc: '用于完善用户资料',
              success: (profileRes) => {
                const userInfo = profileRes.userInfo
                
                that.request({
                  url: '/api/users/login',
                  method: 'POST',
                  data: {
                    openId: mockOpenId,
                    nickName: userInfo.nickName,
                    avatarUrl: userInfo.avatarUrl
                  },
                  success: (loginRes) => {
                    if (loginRes.code === 200) {
                      const data = loginRes.data
                      that.globalData.userId = data.userId
                      that.globalData.openId = mockOpenId
                      that.globalData.userInfo = userInfo
                      
                      wx.setStorageSync('userId', data.userId)
                      wx.setStorageSync('openId', mockOpenId)
                      wx.setStorageSync('userInfo', userInfo)
                      
                      resolve(data)
                    } else {
                      reject(new Error(loginRes.message))
                    }
                  },
                  fail: (err) => {
                    console.error('登录请求失败', err)
                    const mockData = {
                      userId: 1,
                      openId: mockOpenId,
                      nickName: userInfo.nickName,
                      avatarUrl: userInfo.avatarUrl
                    }
                    that.globalData.userId = 1
                    that.globalData.openId = mockOpenId
                    that.globalData.userInfo = userInfo
                    
                    wx.setStorageSync('userId', 1)
                    wx.setStorageSync('openId', mockOpenId)
                    wx.setStorageSync('userInfo', userInfo)
                    
                    resolve(mockData)
                  }
                })
              },
              fail: (err) => {
                console.error('获取用户信息失败', err)
                reject(err)
              }
            })
          } else {
            reject(new Error('登录失败：' + res.errMsg))
          }
        },
        fail: (err) => {
          reject(err)
        }
      })
    })
  },

  request: function (options) {
    const that = this
    const url = that.globalData.baseUrl + options.url
    const method = options.method || 'GET'
    const data = options.data || {}
    
    const userId = that.globalData.userId
    if (userId) {
      if (method === 'GET') {
        data.userId = userId
      } else if (url.indexOf('userId') === -1) {
        data.userId = userId
      }
    }
    
    wx.showLoading({
      title: '加载中...',
      mask: true
    })
    
    return new Promise((resolve, reject) => {
      wx.request({
        url: url,
        method: method,
        data: data,
        header: {
          'Content-Type': 'application/json'
        },
        success: (res) => {
          wx.hideLoading()
          if (res.statusCode === 200) {
            if (options.success) {
              options.success(res.data)
            }
            resolve(res.data)
          } else {
            if (options.fail) {
              options.fail(res)
            }
            reject(new Error('请求失败：' + res.statusCode))
          }
        },
        fail: (err) => {
          wx.hideLoading()
          console.error('网络请求失败', err)
          if (options.fail) {
            options.fail(err)
          }
          reject(err)
        }
      })
    })
  },

  showToast: function (title, icon) {
    wx.showToast({
      title: title,
      icon: icon || 'none',
      duration: 2000
    })
  }
})
