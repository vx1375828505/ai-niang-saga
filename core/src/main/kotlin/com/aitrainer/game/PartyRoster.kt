package com.aitrainer.game

import kotlin.math.max

/**
 * 纯 Kotlin 队伍与候补编组规则（零 libGDX 依赖）：
 * 涵盖开局选队、主线升级重建、招募入队/候补、换人与离队校验。
 */
object PartyRoster {
    const val MAX_PARTY_SIZE = 6

    enum class RecruitOutcome {
        ALREADY_OR_INVALID,
        JOINED_PARTY,
        JOINED_BENCH
    }

    sealed interface BenchActionResult {
        data class Swapped(val incoming: Mon, val outgoing: Mon) : BenchActionResult
        data class Promoted(val incoming: Mon) : BenchActionResult
        object PartyFull : BenchActionResult
    }

    sealed interface MoveToBenchResult {
        object NoSelection : MoveToBenchResult
        object LastMember : MoveToBenchResult
        data class Moved(val member: Mon) : MoveToBenchResult
    }

    /** 判断角色是否已入队或在候补席。 */
    fun isRecruited(id: String, party: List<Mon>, bench: List<Mon>): Boolean =
        party.any { it.def.id == id } || bench.any { it.def.id == id }

    /** 构建初始出战队伍：所选首发在 0 号位，其余初始搭档依次补足至上限 6 人。 */
    fun buildStarterParty(
        leadId: String,
        starters: List<String>,
        teamLv: Int,
        unitFactory: (String, Int) -> Mon
    ): List<Mon> {
        val out = mutableListOf(unitFactory(leadId, teamLv))
        starters.filter { it != leadId }.forEach { other ->
            if (out.size < MAX_PARTY_SIZE) out.add(unitFactory(other, teamLv))
        }
        return out
    }

    /** 主线推进后按新队伍等级重建出战与候补全员数值并回满体力。 */
    fun levelUpRoster(
        party: MutableList<Mon>,
        bench: MutableList<Mon>,
        newLv: Int,
        unitFactory: (String, Int) -> Mon
    ) {
        val oldParty = party.toList()
        party.clear()
        oldParty.forEach { party.add(unitFactory(it.def.id, newLv)) }
        val oldBench = bench.toList()
        bench.clear()
        oldBench.forEach { bench.add(unitFactory(it.def.id, newLv)) }
    }

    /** 招募新伙伴：未满 6 人直接进出战队，满 6 人进入候补席；已拥有或无卡则忽略。 */
    fun recruitPartner(
        id: String,
        cards: Map<String, CardDef>,
        party: MutableList<Mon>,
        bench: MutableList<Mon>,
        teamLv: Int,
        unitFactory: (String, Int) -> Mon
    ): RecruitOutcome {
        if (!cards.containsKey(id) || isRecruited(id, party, bench)) {
            return RecruitOutcome.ALREADY_OR_INVALID
        }
        val unit = unitFactory(id, teamLv)
        return if (party.size >= MAX_PARTY_SIZE) {
            bench.add(unit)
            RecruitOutcome.JOINED_BENCH
        } else {
            party.add(unit)
            RecruitOutcome.JOINED_PARTY
        }
    }

    /** 队伍界面点击候补成员：已选中出战位则交换，未满员则上阵，否则提示满员。 */
    fun swapOrPromoteBench(
        party: MutableList<Mon>,
        bench: MutableList<Mon>,
        selectedPartyIdx: Int,
        benchMember: Mon
    ): BenchActionResult = when {
        selectedPartyIdx in party.indices -> {
            val idx = bench.indexOf(benchMember)
            if (idx >= 0) {
                val out = party[selectedPartyIdx]
                party[selectedPartyIdx] = benchMember
                bench[idx] = out
                BenchActionResult.Swapped(benchMember, out)
            } else {
                BenchActionResult.PartyFull
            }
        }
        party.size < MAX_PARTY_SIZE -> {
            bench.remove(benchMember)
            party.add(benchMember)
            BenchActionResult.Promoted(benchMember)
        }
        else -> BenchActionResult.PartyFull
    }

    /** 队伍界面将选中成员调入候补席（至少保留 1 名出战成员）。 */
    fun movePartyToBench(
        party: MutableList<Mon>,
        bench: MutableList<Mon>,
        selectedPartyIdx: Int
    ): MoveToBenchResult {
        if (selectedPartyIdx !in party.indices) return MoveToBenchResult.NoSelection
        if (party.size <= 1) return MoveToBenchResult.LastMember
        val removed = party.removeAt(selectedPartyIdx)
        bench.add(removed)
        return MoveToBenchResult.Moved(removed)
    }

    /** 裁剪当前出战索引至合法范围。 */
    fun clampActiveIndex(partySize: Int, activeIdx: Int): Int =
        activeIdx.coerceIn(0, max(0, partySize - 1))

    /** 优先保持当前出战位（若存活），否则选择首位存活队员，全倒则回退 0。 */
    fun firstAliveIndex(party: List<Mon>, preferredIdx: Int): Int {
        if ((party.getOrNull(preferredIdx)?.hp ?: 0) > 0) return preferredIdx
        val alive = party.indexOfFirst { it.hp > 0 }
        return if (alive >= 0) alive else 0
    }
}
