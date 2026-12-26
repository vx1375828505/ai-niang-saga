package com.aitrainer.game.battle

import com.aitrainer.game.Mon

/** 画面里的出场单位和战斗结算快照之间的转换。不碰绘制、扣费和存档。 */
object BattleBridge {
    fun fighter(member: Mon): Fighter = Fighter(
        member.def.id,
        member.def.type,
        member.hp,
        member.hpMax,
        member.atk,
        member.df,
        member.status,
        member.statusTurn,
        member.def.skills
    )

    fun applyParty(party: List<Mon>, state: BattleState) {
        party.forEachIndexed { index, member ->
            state.party.getOrNull(index)?.takeIf { it.id == member.def.id }?.let { apply(member, it) }
        }
    }

    fun applyFoe(foe: Mon?, state: BattleState) {
        foe?.let { apply(it, state.foe) }
    }

    private fun apply(member: Mon, fighter: Fighter) {
        member.hp = fighter.hp
        member.atk = fighter.atk
        member.df = fighter.df
        member.status = fighter.status
        member.statusTurn = fighter.statusTurn
    }
}
