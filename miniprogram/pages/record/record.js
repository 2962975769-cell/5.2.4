const app = getApp()

Page({
  data: {
    formData: {
      amount: '',
      category: '',
      isPlanned: null,
      mood: '',
      description: ''
    },
    categories: [
      { label: '餐饮', value: '餐饮' },
      { label: '购物', value: '购物' },
      { label: '娱乐', value: '娱乐' },
      { label: '交通', value: '交通' },
      { label: '医疗', value: '医疗' },
      { label: '教育', value: '教育' },
      { label: '住房', value: '住房' },
      { label: '投资', value: '投资' },
      { label: '其他', value: '其他' }
    ],
    moods: [
      { label: '开心', value: '开心' },
      { label: '疲惫', value: '疲惫' },
      { label: '焦虑', value: '焦虑' },
      { label: '无聊', value: '无聊' },
      { label: '兴奋', value: '兴奋' },
      { label: '愤怒', value: '愤怒' },
      { label: '平静', value: '平静' },
      { label: '悲伤', value: '悲伤' },
      { label: '其他', value: '其他' }
    ],
    submitting: false,
    predictionResult: null,
    savedRecordId: null
  },

  onLoad: function (options) {
    if (options.category) {
      this.setData({
        'formData.category': options.category
      })
    }
  },

  onInputAmount: function (e) {
    this.setData({
      'formData.amount': e.detail.value
    })
  },

  selectCategory: function (e) {
    this.setData({
      'formData.category': e.currentTarget.dataset.value
    })
  },

  selectIsPlanned: function (e) {
    this.setData({
      'formData.isPlanned': e.currentTarget.dataset.value
    })
  },

  selectMood: function (e) {
    this.setData({
      'formData.mood': e.currentTarget.dataset.value
    })
  },

  onInputDescription: function (e) {
    this.setData({
      'formData.description': e.detail.value
    })
  },

  validateForm: function () {
    const { formData } = this.data
    
    if (!formData.amount || parseFloat(formData.amount) <= 0) {
      app.showToast('请输入有效的消费金额')
      return false
    }
    
    if (!formData.category) {
      app.showToast('请选择消费品类')
      return false
    }
    
    if (formData.isPlanned === null) {
      app.showToast('请选择是否计划内消费')
      return false
    }
    
    if (!formData.mood) {
      app.showToast('请选择当前心情')
      return false
    }
    
    return true
  },

  submitRecord: function () {
    if (!this.validateForm()) {
      return
    }
    
    this.setData({ submitting: true })
    
    const submitData = {
      amount: parseFloat(this.data.formData.amount),
      category: this.data.formData.category,
      isPlanned: this.data.formData.isPlanned,
      mood: this.data.formData.mood,
      description: this.data.formData.description
    }
    
    if (!app.globalData.userId) {
      this.simulatePrediction(submitData)
      return
    }
    
    app.request({
      url: '/api/consumption/predict',
      method: 'POST',
      data: submitData,
      success: (res) => {
        if (res.code === 200) {
          this.setData({
            predictionResult: res.data,
            submitting: false
          })
        } else {
          this.simulatePrediction(submitData)
        }
      },
      fail: (err) => {
        console.error('预测请求失败', err)
        this.simulatePrediction(submitData)
      }
    })
  },

  simulatePrediction: function (data) {
    const { isPlanned, mood, category } = data
    
    let isImpulsive = false
    let confidence = 0.5
    let reason = ''
    let suggestion = ''
    
    const moodImpulsivity = {
      '兴奋': 0.9,
      '无聊': 0.8,
      '愤怒': 0.8,
      '焦虑': 0.7,
      '开心': 0.7,
      '疲惫': 0.6,
      '悲伤': 0.6,
      '平静': 0.1,
      '其他': 0.5
    }
    
    const categoryImpulsivity = {
      '购物': 0.8,
      '娱乐': 0.7,
      '餐饮': 0.5,
      '其他': 0.5,
      '交通': 0.2,
      '教育': 0.2,
      '投资': 0.3,
      '医疗': 0.1,
      '住房': 0.1
    }
    
    let score = 0
    if (!isPlanned) score += 0.4
    score += (moodImpulsivity[mood] || 0.5) * 0.3
    score += (categoryImpulsivity[category] || 0.5) * 0.3
    
    isImpulsive = score > 0.5
    confidence = Math.min(Math.abs(score - 0.5) + 0.5, 0.95)
    
    if (isImpulsive) {
      reason = '基于启发式规则分析：\n'
      if (!isPlanned) reason += '- 这是计划外消费\n'
      reason += `- 消费品类：${category}\n`
      reason += `- 当时心情：${mood}`
      
      const suggestions = {
        '开心': '开心时消费可能会超出预期，建议您先冷静一下，或者设置一个开心时的消费限额。',
        '疲惫': '疲惫状态下容易做出冲动决策，建议您休息好后再考虑是否需要购买。',
        '焦虑': '焦虑时可能会通过消费来缓解情绪，建议您尝试其他放松方式，如散步、听音乐。',
        '无聊': '无聊时购物容易变成习惯，建议您找些其他事情来打发时间。',
        '兴奋': '兴奋状态下容易冲动消费，建议您等兴奋劲过去后再决定是否购买。',
        '愤怒': '愤怒时消费可能是发泄方式，建议您先冷静下来再做决定。',
        '平静': '平静状态下的消费决策通常较为理性，继续保持！',
        '悲伤': '悲伤时可能会通过消费寻求慰藉，建议您先处理好情绪再考虑购物。',
        '其他': '建议您在消费前先问自己：这是我真正需要的吗？'
      }
      suggestion = suggestions[mood] || suggestions['其他']
    } else {
      reason = '基于启发式规则分析：这看起来是一笔理性消费。'
      suggestion = '这次消费看起来很理性，继续保持良好的消费习惯！'
    }
    
    this.setData({
      predictionResult: {
        isImpulsive: isImpulsive,
        result: isImpulsive ? '冲动消费' : '理性消费',
        confidence: confidence,
        reason: reason,
        suggestion: suggestion
      },
      submitting: false
    })
  },

  saveWithFeedback: function (e) {
    const isImpulsive = e.currentTarget.dataset.isImpulsive
    const { formData, predictionResult } = this.data
    
    const submitData = {
      amount: parseFloat(formData.amount),
      category: formData.category,
      isPlanned: formData.isPlanned,
      mood: formData.mood,
      description: formData.description,
      isImpulsive: isImpulsive
    }
    
    wx.showLoading({ title: '保存中...' })
    
    if (!app.globalData.userId) {
      wx.hideLoading()
      app.showToast('保存成功（模拟）', 'success')
      this.resetForm()
      wx.switchTab({
        url: '/pages/index/index'
      })
      return
    }
    
    app.request({
      url: '/api/consumption',
      method: 'POST',
      data: submitData,
      success: (res) => {
        wx.hideLoading()
        if (res.code === 200) {
          app.showToast('保存成功', 'success')
          this.resetForm()
          wx.switchTab({
            url: '/pages/index/index'
          })
        } else {
          app.showToast(res.message || '保存失败')
        }
      },
      fail: (err) => {
        wx.hideLoading()
        console.error('保存失败', err)
        app.showToast('保存成功（模拟）', 'success')
        this.resetForm()
        wx.switchTab({
          url: '/pages/index/index'
        })
      }
    })
  },

  resetForm: function () {
    this.setData({
      formData: {
        amount: '',
        category: '',
        isPlanned: null,
        mood: '',
        description: ''
      },
      predictionResult: null,
      savedRecordId: null
    })
  }
})
