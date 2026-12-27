<template>
  <article class="card result">
    <div class="meta">
      <span>{{ ICONS[r.sport] }} {{ r.sportLabel }} · <strong>{{ r.competition }}</strong></span>
      <span v-if="r.stage" class="muted"> · {{ r.stage }}</span>
    </div>

    <div v-if="r.format === 'MATCH'" class="match">
      <span :class="{ win: r.winner === 1 }">{{ r.side1 }}</span>
      <span class="score">{{ r.score1 != null ? `${r.score1} – ${r.score2}` : r.winner === 0 ? 'nul' : 'contre' }}</span>
      <span :class="{ win: r.winner === 2 }">{{ r.side2 }}</span>
    </div>
    <p v-if="r.scoreDetail" class="small muted detail">{{ r.scoreDetail }}</p>

    <table v-if="r.format === 'RANKING'" class="ranking">
      <tbody>
        <tr v-for="(l, i) in shownRanking" :key="i">
          <td class="pos">{{ l.position ?? i + 1 }}</td>
          <td>{{ l.name }} <span v-if="l.country" class="muted small">{{ l.country }}</span></td>
          <td class="perf">{{ l.performance }}</td>
        </tr>
      </tbody>
    </table>
    <button v-if="r.format === 'RANKING' && r.ranking.length > TOP" type="button" class="link" @click="open = !open">
      {{ open ? 'Réduire' : `Tout le classement (${r.ranking.length})` }}
    </button>

    <p v-if="r.summary" class="summary">{{ r.summary }}</p>
    <a v-if="safeUrl" :href="safeUrl" target="_blank" rel="noopener noreferrer" class="small">Source</a>
  </article>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ICONS } from '../sports'

const props = defineProps({ r: { type: Object, required: true } })
const TOP = 3
const open = ref(false)
const shownRanking = computed(() => (open.value ? props.r.ranking : props.r.ranking.slice(0, TOP)))
// Le serveur n'accepte que http(s) ; on revérifie avant d'en faire un lien
const safeUrl = computed(() => (/^https?:\/\//i.test(props.r.sourceUrl ?? '') ? props.r.sourceUrl : null))
</script>

<style scoped>
.result { display: flex; flex-direction: column; gap: 6px; }
.meta { font-size: 0.86rem; }
.match { display: grid; grid-template-columns: 1fr auto 1fr; gap: 10px; align-items: center; font-size: 1.05rem; }
.match span:last-child { text-align: right; }
.score { font-weight: 800; font-variant-numeric: tabular-nums; white-space: nowrap; }
.win { font-weight: 700; }
.detail { margin: 0; }
.ranking { border-collapse: collapse; width: 100%; font-size: 0.92rem; }
.ranking td { padding: 3px 6px; border-bottom: 1px solid var(--border); }
.pos { width: 2.2em; font-weight: 700; text-align: right; }
.perf { text-align: right; font-variant-numeric: tabular-nums; white-space: nowrap; }
.summary { margin: 2px 0 0; line-height: 1.4; }
.link { align-self: flex-start; border: 0; background: none; color: var(--accent); cursor: pointer; padding: 0; font: inherit; font-size: 0.88rem; }
</style>
