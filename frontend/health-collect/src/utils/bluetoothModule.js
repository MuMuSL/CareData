/**
 * 蓝牙通信模块 — 基于 Web Bluetooth API
 *
 * 第一层：BLE 底层通信（连接、断开、自动重连、Notify 监听）
 * 第二层：协议解析（STM32 原始字符串 → 结构化数据对象）
 *
 * 使用观察者模式（回调注册）与外部通信，完全解耦 UI。
 */

// HC-05 / HM-10 BLE 标准透传 Service & Characteristic
const BLE_SERVICE = '0000ffe0-0000-1000-8000-00805f9b34fb'
const BLE_CHAR    = '0000ffe1-0000-1000-8000-00805f9b34fb'

// 常见 BLE 透传模块名称前缀（用于设备扫描过滤）
const BLE_NAME_PREFIXES = ['HC', 'HM', 'BT', 'MLT', 'JDY', 'AT', 'CC']

export function createBluetoothModule() {
  /* ---- 内部状态 ---- */
  let device = null
  let server = null
  let characteristic = null
  let buffer = ''
  let connected = false
  let autoReconnect = true
  let reconnectTimer = null
  const decoder = new TextDecoder()

  /* ---- 回调注册表 ---- */
  const callbacks = {
    onData:       null,   // (dataObj: {HR, SPO2, Temperature}) => void
    onRawData:    null,   // (rawString) => void
    onConnect:    null,   // (deviceName) => void
    onDisconnect: null,   // () => void
    onReconnecting: null, // () => void
    onError:      null,   // (errorMsg) => void
    onLog:        null    // (msg) => void
  }

  function log(msg) { callbacks.onLog?.(msg) }

  /* ===========================================================
   * 第二层：协议解析
   * 原始数据示例:
   *   ->$Heartrate:89#,$Spo2:98#,$Temperature: 36.5#,$Steps:0#,...send ok.
   *
   * 解析步骤:
   *   1. 去掉 "->" 前缀、"send ok." 尾部、换行符
   *   2. 按逗号 "," 分割为多个键值对
   *   3. 每个键值对按 ":" 分割
   *   4. 去掉 "$" 和 "#" 等特殊字符
   *   5. 字段名映射
   * =========================================================== */
  function parseData(raw) {
    // 清理前缀/后缀
    let cleaned = raw
      .replace(/^->/, '')
      .replace(/send\s*ok\.?/gi, '')
      .replace(/[\r\n]/g, '')
      .trim()

    const parts = cleaned.split(',').filter(Boolean)
    const dataObj = {}

    for (const part of parts) {
      const colonIdx = part.indexOf(':')
      if (colonIdx === -1) continue

      const key = part.substring(0, colonIdx).replace(/[$#\s]/g, '').toLowerCase()
      const val = part.substring(colonIdx + 1).replace(/[$#\s]/g, '')

      switch (key) {
        case 'heartrate':
          dataObj.HR = parseInt(val) || 0
          break
        case 'spo2':
          dataObj.SPO2 = parseInt(val) || 0
          break
        case 'temperature':
          dataObj.Temperature = parseFloat(val) || 0
          break
        case 'steps':
          dataObj.Steps = parseInt(val) || 0
          break
        case 'mileage':
          dataObj.Mileage = parseFloat(val) || 0
          break
        case 'hour':
          dataObj.Hour = val
          break
        case 'min':
          dataObj.Min = val
          break
        case 'sec':
          dataObj.Sec = val
          break
      }
    }

    return dataObj
  }

  /* ===========================================================
   * 第一层：BLE 通信
   * =========================================================== */

  /** 处理接收缓冲区，按 "send ok." 分帧 */
  function processBuffer() {
    const END = 'send ok.'
    let idx
    while ((idx = buffer.indexOf(END)) !== -1) {
      const frame = buffer.substring(0, idx + END.length).trim()
      buffer = buffer.substring(idx + END.length)

      // 触发原始数据回调
      callbacks.onRawData?.(frame)

      // 解析并触发结构化数据回调
      const dataObj = parseData(frame)
      if (dataObj.HR !== undefined || dataObj.SPO2 !== undefined || dataObj.Temperature !== undefined) {
        callbacks.onData?.(dataObj)
      }
    }
    // 防止缓冲区溢出
    if (buffer.length > 2000) buffer = buffer.slice(-500)
  }

  /** BLE Notify 收到数据 */
  function onCharChanged(event) {
    const bytes = event.target.value
    const text = decoder.decode(bytes, { stream: true })
    buffer += text
    processBuffer()
  }

  /** GATT 断开事件 */
  function onGattDisconnected() {
    if (!connected) return
    connected = false
    characteristic = null
    server = null
    stopPolling()
    callbacks.onDisconnect?.()
    log('[蓝牙] 连接已断开')

    if (autoReconnect && device) {
      log('[蓝牙] 将在 3 秒后自动重连...')
      callbacks.onReconnecting?.()
      reconnectTimer = setTimeout(reconnect, 3000)
    }
  }

  /** 内部连接流程（复用于首次连接和重连） */
  async function openGatt(gattDevice) {
    log('[蓝牙] 正在建立 GATT 连接...')
    server = await gattDevice.gatt.connect()

    log('[蓝牙] GATT 已连接，正在查找服务...')
    const service = await server.getPrimaryService(BLE_SERVICE)

    log('[蓝牙] 服务已找到，正在获取特征值...')
    characteristic = await service.getCharacteristic(BLE_CHAR)

    // 检查特征值是否支持 Notify
    if (characteristic.properties.notify) {
      await characteristic.startNotifications()
      characteristic.addEventListener('characteristicvaluechanged', onCharChanged)
      log('[蓝牙] 已启用 Notify 监听')
    } else if (characteristic.properties.read) {
      // 部分模块不支持 Notify，使用轮询读取作为降级方案
      log('[蓝牙] 设备不支持 Notify，使用轮询读取模式')
      startPolling()
    } else {
      log('[蓝牙] 警告：特征值既不支持 Notify 也不支持 Read')
    }

    connected = true
    buffer = ''
    callbacks.onConnect?.(gattDevice.name || 'BLE Device')
    log(`[蓝牙] 已连接 ${gattDevice.name || 'BLE Device'}`)
  }

  /** 轮询读取模式（Notify 不可用时的降级方案） */
  let pollTimer = null
  function startPolling() {
    stopPolling()
    pollTimer = setInterval(async () => {
      if (!characteristic || !connected) { stopPolling(); return }
      try {
        const value = await characteristic.readValue()
        const text = decoder.decode(value, { stream: true })
        if (text.trim()) {
          buffer += text
          processBuffer()
        }
      } catch (e) {
        // 读取失败不中断轮询，可能只是暂时的
      }
    }, 200)
  }
  function stopPolling() {
    clearInterval(pollTimer)
    pollTimer = null
  }

  /* ---- 公开方法 ---- */

  /**
   * 扫描并连接设备（需用户手势触发）
   *
   * 连接策略：
   * 1. 先用名称前缀过滤 + 服务UUID过滤组合扫描（覆盖大多数BLE透传模块）
   * 2. 如果过滤扫描失败（设备不在列表中），自动降级为全设备扫描
   */
  async function connect() {
    if (!isSupported()) {
      callbacks.onError?.('浏览器不支持 Web Bluetooth API，请使用 Chrome / Edge')
      return
    }

    try {
      // 策略1：使用名称前缀 + 服务UUID 组合过滤
      log('[蓝牙] 正在扫描设备...')
      const filters = [
        { services: [BLE_SERVICE] },
        ...BLE_NAME_PREFIXES.map(prefix => ({ namePrefix: prefix }))
      ]

      try {
        device = await navigator.bluetooth.requestDevice({
          filters,
          optionalServices: [BLE_SERVICE]
        })
      } catch (filterErr) {
        // 用户取消选择，直接返回
        if (filterErr.name === 'NotFoundError') return

        // 策略2：降级为接受所有设备
        log('[蓝牙] 过滤扫描失败，切换到全设备扫描模式...')
        device = await navigator.bluetooth.requestDevice({
          acceptAllDevices: true,
          optionalServices: [BLE_SERVICE]
        })
      }

      device.addEventListener('gattserverdisconnected', onGattDisconnected)
      log(`[蓝牙] 已选择设备: ${device.name || '未知设备'}，正在连接...`)
      await openGatt(device)
    } catch (e) {
      if (e.name === 'NotFoundError') return  // 用户取消
      log('[连接失败] ' + e.message)
      callbacks.onError?.('连接失败: ' + e.message)
    }
  }

  /** 手动断开 */
  async function disconnect() {
    autoReconnect = false
    clearTimeout(reconnectTimer)
    stopPolling()
    try {
      if (characteristic) {
        characteristic.removeEventListener('characteristicvaluechanged', onCharChanged)
        await characteristic.stopNotifications().catch(() => {})
        characteristic = null
      }
      if (device?.gatt?.connected) {
        device.gatt.disconnect()
      }
    } catch (e) { /* ignore */ }
    connected = false
    server = null
    device = null
    log('[蓝牙] 已手动断开')
    callbacks.onDisconnect?.()
    autoReconnect = true
  }

  /** 自动重连已配对设备 */
  async function reconnect() {
    if (connected || !device) return
    try {
      log('[蓝牙] 正在重连...')
      await openGatt(device)
    } catch (e) {
      log('[重连失败] ' + e.message)
      if (autoReconnect) {
        reconnectTimer = setTimeout(reconnect, 5000)
      }
    }
  }

  /** 注册回调 */
  function on(event, cb) {
    if (event in callbacks) callbacks[event] = cb
  }

  /** 浏览器是否支持 */
  function isSupported() {
    return 'bluetooth' in navigator
  }

  /** 是否已连接 */
  function isConnected() {
    return connected
  }

  /** 销毁模块 */
  function destroy() {
    autoReconnect = false
    clearTimeout(reconnectTimer)
    stopPolling()
    disconnect()
  }

  return { connect, disconnect, reconnect, on, isSupported, isConnected, destroy }
}