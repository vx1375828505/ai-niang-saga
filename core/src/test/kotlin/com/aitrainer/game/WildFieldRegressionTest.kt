package com.aitrainer.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T72 Wild.Field 后端回归测试。
 * 覆盖：7 只野怪独立刷新、24 步边界、重复击败幂等、胜场上限、
 * 以及损坏/截断/越界/空白旧存档兼容性。
 */
class WildFieldRegressionTest {

    @Test fun sevenBeastsRefreshIndependently() {
        assertEquals(7, Wild.all.size)
        assertEquals(7, Wild.all.map { it.id }.toSet().size)
        assertEquals(Wild.all.size, Wild.byId.size)

        val field = Wild.Field()
        for (b in Wild.all) {
            assertTrue(b.id, field.available(b))
            assertEquals(b.id, 0, field.remaining(b))
        }

        // 交错击败 7 只野怪，每只间隔 3 步，互不干扰
        for ((i, b) in Wild.all.withIndex()) {
            field.defeat(b)
            assertEquals(i + 1, field.wins)
            assertEquals(24, field.remaining(b))
            assertFalse(field.available(b))
            if (i < Wild.all.lastIndex) {
                repeat(3) { field.step() }
            }
        }

        // 第 0 只已过 18 步 -> 剩余 6；第 6 只刚击败 -> 剩余 24
        for ((i, b) in Wild.all.withIndex()) {
            val expected = 24 - (Wild.all.lastIndex - i) * 3
            assertEquals(b.id, expected, field.remaining(b))
            assertFalse(b.id, field.available(b))
        }

        // 再走 6 步：只有第 0 只刷新，其余 6 只仍在冷却
        repeat(6) { field.step() }
        assertTrue(field.available(Wild.all[0]))
        assertEquals(0, field.remaining(Wild.all[0]))
        for (i in 1..Wild.all.lastIndex) {
            val expected = 24 - (Wild.all.lastIndex - i) * 3 - 6
            assertFalse(Wild.all[i].id, field.available(Wild.all[i]))
            assertEquals(Wild.all[i].id, expected, field.remaining(Wild.all[i]))
        }

        // 再走 18 步：全部恢复可挑战
        repeat(18) { field.step() }
        for (b in Wild.all) {
            assertTrue(b.id, field.available(b))
            assertEquals(b.id, 0, field.remaining(b))
        }
    }

    @Test fun exactTwentyFourStepBoundaryAndNoNegativeWait() {
        val field = Wild.Field()
        val beast = Wild.all[3]

        field.defeat(beast)
        assertEquals(24, field.remaining(beast))
        assertFalse(field.available(beast))

        repeat(23) { field.step() }
        assertEquals(1, field.remaining(beast))
        assertFalse(field.available(beast))

        field.step()
        assertEquals(0, field.remaining(beast))
        assertTrue(field.available(beast))

        // 继续走步不会变成负数
        repeat(10) { field.step() }
        assertEquals(0, field.remaining(beast))
        assertTrue(field.available(beast))
    }

    @Test fun repeatedDefeatOnCooldownIsIdempotentAndDoesNotResetTimer() {
        val field = Wild.Field()
        val beast = Wild.all[1]

        field.defeat(beast)
        assertEquals(1, field.wins)
        assertEquals(24, field.remaining(beast))

        // 冷却期第 0 / 10 / 23 步重复调用 defeat，均不加胜场、不重置计时
        field.defeat(beast)
        assertEquals(1, field.wins)
        assertEquals(24, field.remaining(beast))

        repeat(10) { field.step() }
        assertEquals(14, field.remaining(beast))
        field.defeat(beast)
        assertEquals(1, field.wins)
        assertEquals(14, field.remaining(beast))

        repeat(13) { field.step() }
        assertEquals(1, field.remaining(beast))
        field.defeat(beast)
        assertEquals(1, field.wins)
        assertEquals(1, field.remaining(beast))

        // 刷新完第 24 步后再次击败，正常计胜场并重新冷却 24 步
        field.step()
        assertTrue(field.available(beast))
        field.defeat(beast)
        assertEquals(2, field.wins)
        assertEquals(24, field.remaining(beast))
    }

    @Test fun winsCapAndLevelFloorHold() {
        val field = Wild.Field()
        val beast = Wild.all[0]
        field.restore("1000000,0,0,0,0,0,0,0")
        assertEquals(1_000_000, field.wins)
        field.defeat(beast)
        assertEquals(1_000_000, field.wins)
        assertEquals(24, field.remaining(beast))

        for (b in Wild.all) {
            assertEquals(1, b.level(0))
            assertEquals(1, b.level(-5))
        }
    }

    @Test fun corruptedTruncatedAndOutOfRangeSavesRestoreSafely() {
        val field = Wild.Field()
        val expected = listOf(0, 3, 7, 12, 18, 23, 24)
        field.restore("42," + expected.joinToString(","))
        assertEquals(42, field.wins)
        Wild.all.forEachIndexed { i, b -> assertEquals(b.id, expected[i], field.remaining(b)) }

        // 往返编码一致
        val copy = Wild.Field()
        copy.restore(field.encode())
        assertEquals(field.encode(), copy.encode())

        // 空串 / 乱码 / 纯空白：清空为 0 胜场且全部可挑战
        for (bad in listOf("", "   ", "corrupt_save", ",,,")) {
            field.restore(bad)
            assertEquals("bad=$bad", 0, field.wins)
            for (b in Wild.all) assertEquals("bad=$bad ${b.id}", 0, field.remaining(b))
        }

        // 负数、超上限、非数字混排、截断字段：均安全夹紧与补 0
        field.restore("-9,-3,99,bad,12")
        assertEquals(0, field.wins)
        assertEquals(listOf(0, 24, 0, 12, 0, 0, 0), Wild.all.map { field.remaining(it) })

        // 超长字段与超上限胜场：夹紧并忽略多余项
        field.restore("9999999,25,24,0,1,2,3,4,extra,99")
        assertEquals(1_000_000, field.wins)
        assertEquals(listOf(24, 24, 0, 1, 2, 3, 4), Wild.all.map { field.remaining(it) })
    }
}
