<template>
  <h1>Résultats</h1>
  <p class="muted">Rugby, handball, basket, hockey, natation, MMA, badminton, tennis de table, athlétisme et volleyball, enregistrés chaque semaine par la veille sportive.</p>

  <div class="chips" role="group" aria-label="Sports">
    <button type="button" class="chip" :class="{ active: !picked.length }" @click="picked = []">Tous</button>
    <button v-for="s in sports" :key="s.sport" type="button" class="chip" :class="{ active: picked.includes(s.sport) }" :aria-pressed="picked.includes(s.sport)" @click="toggle(s.sport)">
      {{ ICONS[s.sport] }} {{ s.label }} <span class="count">{{ s.count }}</span>
    </button>
  </div>

  <div class="filters">
    <select v-model="period" aria-label="Période">
      <option v-for="p in PERIODS" :key="p.id" :value="p.id">{{ p.label }}</option>
    </select>
    <template v-if="period === 'custom'">
      <label class="small">du <input v-model="from" type="date" /></label>
      <label class="small">au <input v-model="to" type="date" /></label>
    </template>
    <select v-if="competitions.length" v-model="competition" aria-label="Compétition">
      <option value="">Toutes les compétitions</option>
      <option v-for="c in competitions" :key="c" :value="c">{{ c }}</option>
    </select>
    <input v-model="query" class="grow" placeholder="Chercher une équipe, un athlète, un pays…" aria-label="Chercher" />
  </div>

  <p v-if="error" class="error" role="alert">{{ error }}</p>
  <p v-else-if="!loading && !items.length" class="muted">Aucun résultat pour ces filtres.</p>
  <p v-else-if="total" class="muted small">{{ total }} résultat{{ total > 1 ? 's' : '' }}</p>

  <section v-for="g in groups" :key="g.date" class="day">
    <h2>{{ day(g.date) }}</h2>
    <div class="grid">
      <ResultCard v-for="r in g.items" :key="r.id" :r="r" />
    </div>
  </section>

  <p v-if="loading" class="muted">Chargement…</p>
  <button v-if="!loading && items.length < total" type="button" class="btn more" @click="load(true)">Voir plus</button>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import ResultCard from '../components/ResultCard.vue'
import api, { errorMessage } from '../services/api'
import { ICONS, PERIODS, day } from '../sports'

const PAGE = 50
const sports = ref([])
const competitions = ref([])
const picked = ref([])
const period = ref('30')
const from = ref('')
const to = ref('')
const competition = ref('')
const query = ref('')
const items = ref([])
const total = ref(0)
const loading = ref(false)
const error = ref('')

const range = computed(() => {
  const p = PERIODS.find(x => x.id === period.value)
  return p.range ? p.range() : { from: from.value, to: to.value }
})
const groups = computed(() => {
  const byDate = new Map()
  items.value.forEach(r => {
    if (!byDate.has(r.date)) byDate.set(r.date, [])
    byDate.get(r.date).push(r)
  })
  return [...byDate].map(([date, list]) => ({ date, items: list }))
})

function toggle(sport) {
  picked.value = picked.value.includes(sport) ? picked.value.filter(s => s !== sport) : [...picked.value, sport]
}

const clean = o => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== '' && v != null && !(Array.isArray(v) && !v.length)))

let request = 0
async function load(more = false) {
  const mine = ++request
  loading.value = true
  error.value = ''
  try {
    const page = more ? Math.ceil(items.value.length / PAGE) : 0
    const res = await api.getResults(clean({ sport: picked.value, ...range.value, q: query.value.trim(), competition: competition.value, page, size: PAGE }))
    if (mine !== request) return // une recherche plus recente est partie
    items.value = more ? [...items.value, ...res.items] : res.items
    total.value = res.total
  } catch (e) {
    if (mine === request) error.value = errorMessage(e)
  } finally {
    if (mine === request) loading.value = false
  }
}
async function loadSports() {
  try {
    sports.value = await api.getSports(clean(range.value))
  } catch (e) {
    error.value = errorMessage(e)
  }
}
async function loadCompetitions() {
  competition.value = ''
  try {
    competitions.value = picked.value.length === 1 ? await api.getCompetitions(picked.value[0]) : []
  } catch {
    competitions.value = []
  }
}

let typing
watch(query, () => {
  clearTimeout(typing)
  typing = setTimeout(() => load(), 300)
})
watch(picked, () => {
  void loadCompetitions()
  void load()
})
watch([range, competition], () => {
  void load()
  void loadSports()
})
void load()
void loadSports()
</script>

<style scoped>
.chips { display: flex; gap: 6px; flex-wrap: wrap; margin: 12px 0; }
.chip { border: 1px solid var(--border); background: var(--panel); border-radius: 999px; padding: 6px 12px; cursor: pointer; font: inherit; }
.chip.active { background: var(--accent); border-color: var(--accent); color: #fff; }
.count { font-size: 0.78rem; opacity: 0.75; margin-left: 2px; }
.day h2 { font-size: 1.02rem; margin: 20px 0 8px; text-transform: capitalize; }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(330px, 1fr)); gap: 10px; }
.more { margin: 18px auto; display: block; }
</style>
