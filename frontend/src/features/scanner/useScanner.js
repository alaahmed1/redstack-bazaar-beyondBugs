import { useCallback, useEffect, useRef, useState } from 'react'
import { Html5Qrcode } from 'html5-qrcode'

export const SCANNER_ELEMENT_ID = 'bb-scanner'

const UUID = /[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/i

// Product codes are product IDs (UUID): the backend has no barcode field.
export const extractProductId = (text) => text?.match(UUID)?.[0] ?? null

function describeCameraError(error) {
  const name = error?.name ?? ''
  const text = String(error?.message ?? error)
  if (name === 'NotAllowedError' || /permission/i.test(text)) return 'Camera permission was denied. Allow camera access in your browser settings and try again.'
  if (name === 'NotFoundError' || /no camera|not found/i.test(text)) return 'No camera was found on this device. Upload an image or type the product ID instead.'
  if (!window.isSecureContext) return 'Camera access needs HTTPS or localhost.'
  return 'The camera could not be started. Upload an image or type the product ID instead.'
}

export function useScanner(onDecoded) {
  const scannerRef = useRef(null)
  const camerasRef = useRef([])
  const cameraIndexRef = useRef(0)
  const onDecodedRef = useRef(onDecoded)
  const [active, setActive] = useState(false)
  const [error, setError] = useState(null)
  const mountedRef = useRef(true)

  useEffect(() => { onDecodedRef.current = onDecoded }, [onDecoded])

  const getScanner = () => {
    if (!scannerRef.current) scannerRef.current = new Html5Qrcode(SCANNER_ELEMENT_ID, { verbose: false })
    return scannerRef.current
  }

  const stop = useCallback(async () => {
    const scanner = scannerRef.current
    if (scanner?.isScanning) {
      try { await scanner.stop() } catch { /* already stopped */ }
    }
    setActive(false)
  }, [])

  const startWith = useCallback(async (cameraId) => {
    setError(null)
    try {
      const scanner = getScanner()
      if (scanner.isScanning) await scanner.stop()
      await scanner.start(cameraId, { fps: 10, qrbox: { width: 260, height: 160 } },
        (text) => onDecodedRef.current(text), () => {})
      // The user may have left the page while the camera was still starting.
      if (!mountedRef.current) { await scanner.stop(); return }
      setActive(true)
    } catch (e) {
      setActive(false)
      setError(describeCameraError(e))
    }
  }, [])

  const start = useCallback(async () => {
    setError(null)
    try {
      camerasRef.current = await Html5Qrcode.getCameras()
    } catch (e) {
      setError(describeCameraError(e))
      return
    }
    if (camerasRef.current.length === 0) { setError(describeCameraError({ name: 'NotFoundError' })); return }
    await startWith(camerasRef.current[cameraIndexRef.current % camerasRef.current.length].id)
  }, [startWith])

  const switchCamera = useCallback(async () => {
    if (camerasRef.current.length < 2) { setError('Only one camera is available.'); return }
    cameraIndexRef.current += 1
    await startWith(camerasRef.current[cameraIndexRef.current % camerasRef.current.length].id)
  }, [startWith])

  const scanFile = useCallback(async (file) => {
    setError(null)
    try {
      const scanner = getScanner()
      if (scanner.isScanning) await stop()
      const result = await scanner.scanFile(file, false)
      onDecodedRef.current(result)
    } catch {
      setError('No readable code was found in that image.')
    }
  }, [stop])

  useEffect(() => {
    mountedRef.current = true
    return () => {
      mountedRef.current = false
      const scanner = scannerRef.current
      if (scanner?.isScanning) scanner.stop().catch(() => {})
    }
  }, [])

  return { active, error, start, stop, switchCamera, scanFile }
}
