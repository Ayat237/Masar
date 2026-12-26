export type Position = { lat: number; lon: number }

/** Beyond this the visitor is probably not in Cairo. */
export const FAR_M = 20_000

/** Asks the browser, which asks the visitor for permission. Browsers allow this only on HTTPS and on localhost. */
export const currentPosition = () =>
  new Promise<Position | 'denied' | 'failed'>((resolve) => {
    if (!navigator.geolocation) return resolve('failed')
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => resolve({ lat: coords.latitude, lon: coords.longitude }),
      (e) => resolve(e.code === e.PERMISSION_DENIED ? 'denied' : 'failed'),
      { enableHighAccuracy: true, timeout: 15_000, maximumAge: 60_000 },
    )
  })
