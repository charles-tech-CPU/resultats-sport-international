import axios from 'axios'

// Ports du backend : HTTP en LAN (http://<ip>), HTTPS via Tailscale.
const PORT_BACKEND_HTTP = 8093
const PORT_BACKEND_HTTPS = 8393

// L'API suit le protocole de la page : une page HTTPS qui appelle une API HTTP est
// bloquee par le navigateur ("contenu mixte").
const API_BASE_URL = window.location.protocol === 'https:'
  ? `https://${window.location.hostname}:${PORT_BACKEND_HTTPS}/api`
  : `http://${window.location.hostname}:${PORT_BACKEND_HTTP}/api`

// Delai maximal d'une requete : au-dela, l'appel echoue avec un message clair plutot que de
// laisser l'ecran en attente indefiniment.
const TIMEOUT_MS = 20_000

export const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: TIMEOUT_MS
})

// Toute requete en echec est journalisee dans la console avec l'appel et ses parametres.
api.interceptors.response.use(
  response => response,
  error => {
    const { method, url, params, timeout } = error.config || {}
    const status = error.response?.status ?? (error.code === 'ECONNABORTED' ? `timeout ${timeout} ms` : error.code)
    console.error(`[API] ${(method || '?').toUpperCase()} ${url}`, params || '', '→', status, errorMessage(error))
    return Promise.reject(error)
  }
)

// Message lisible pour l'utilisateur : celui de l'API ({ error: "..." }) s'il y en a un,
// sinon un message selon le type d'echec (delai depasse, serveur injoignable, code HTTP).
export function errorMessage(e) {
  const apiMessage = e?.response?.data?.error
  if (apiMessage) return apiMessage
  if (e?.code === 'ECONNABORTED' || e?.code === 'ETIMEDOUT') {
    return `Le serveur ne répond pas (délai de ${Math.round((e.config?.timeout || TIMEOUT_MS) / 1000)} s dépassé). Réessaie dans un instant.`
  }
  if (e?.response) {
    const status = e.response.status
    if (status === 404) return 'Ressource introuvable (404).'
    if (status === 503) return 'Service momentanément indisponible (503). Réessaie dans un instant.'
    if (status >= 500) return `Erreur du serveur (${status}). Réessaie, et si le problème persiste, consulte les logs du backend.`
    return `Requête refusée (${status}).`
  }
  if (e?.request || e?.code === 'ERR_NETWORK') {
    return 'Serveur injoignable : vérifie ta connexion et que le backend est lancé.'
  }
  return e?.message || 'Erreur inconnue'
}

export const data = r => r.data
