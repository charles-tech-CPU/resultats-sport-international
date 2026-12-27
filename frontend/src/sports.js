export const ICONS = {
  RUGBY: '🏉',
  HANDBALL: '🤾',
  BASKETBALL: '🏀',
  HOCKEY: '🏒',
  NATATION: '🏊',
  MMA: '🥊',
  BADMINTON: '🏸',
  TENNIS_DE_TABLE: '🏓',
  ATHLETISME: '🏃',
  VOLLEYBALL: '🏐'
}

const iso = d => d.toISOString().slice(0, 10)
const daysAgo = n => {
  const d = new Date()
  d.setDate(d.getDate() - n)
  return iso(d)
}

// Periodes proposees : from / to au format AAAA-MM-JJ (vide = sans limite)
export const PERIODS = [
  { id: '7', label: '7 derniers jours', range: () => ({ from: daysAgo(7), to: '' }) },
  { id: '30', label: '30 derniers jours', range: () => ({ from: daysAgo(30), to: '' }) },
  { id: 'year', label: 'Cette année', range: () => ({ from: `${new Date().getFullYear()}-01-01`, to: '' }) },
  { id: 'all', label: 'Tout', range: () => ({ from: '', to: '' }) },
  { id: 'custom', label: 'Choisir…', range: null }
]

const dayFormat = new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' })
export const day = date => dayFormat.format(new Date(`${date}T00:00:00Z`))
