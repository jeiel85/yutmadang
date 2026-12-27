package com.jeiel85.yutmadang.view

import com.jeiel85.yutmadang.core.Gear
import com.jeiel85.yutmadang.core.House
import com.jeiel85.yutmadang.core.Sticks
import com.jeiel85.yutmadang.core.Toss

/** What things are called and what they do. */
object Words {
    fun name(t: Toss) = when (t) { Toss.OUT -> "낙"; Toss.BACK -> "뒷도"; Toss.DO -> "도"; Toss.GAE -> "개"; Toss.GEOL -> "걸"; Toss.YUT -> "윷"; Toss.MO -> "모" }
    fun steps(t: Toss) = when (t) { Toss.OUT -> "멍석 밖"; Toss.BACK -> "뒤로 한 칸"; else -> "${t.steps}칸" }
    fun name(h: House) = when (h) {
        House.RICE -> "쌀가게"; House.TAFFY -> "엿장수"; House.INN -> "주막"; House.WELL -> "우물"; House.TOTEM -> "장승"; House.SMITH -> "대장간"; House.CLOTH -> "포목점"; House.BARN -> "곳간"; House.FERRY -> "나루터"
        House.SCHOOL -> "서당"; House.RING -> "씨름판"; House.FLOWER -> "꽃밭"; House.CAVE -> "도깨비굴"; House.BELL -> "종루"
    }
    fun effect(h: House) = when (h) {
        House.RICE -> "멈추면 9냥"; House.TAFFY -> "지나가기만 해도 4냥, 멈추면 5냥"; House.INN -> "멈추면 3냥, 윷을 한 번 더 던져요"; House.WELL -> "멈추면 3냥, 두 칸을 더 가요"; House.TOTEM -> "지나가면 남은 걸음의 벌이가 두 배"
        House.SMITH -> "4냥, 멈출 때마다 4냥씩 비싸져요"; House.CLOTH -> "5냥, 업은 말이 많으면 몇 곱절"; House.BARN -> "이 마당에서 번 돈의 여섯째 몫을 더"; House.FERRY -> "멈추면 5냥, 다음 나루터로 건너가요"
        House.SCHOOL -> "윷판에 있는 집 종류마다 3냥"; House.RING -> "5냥, 가까운 도깨비를 메다꽂아요"; House.FLOWER -> "꽃밭이 늘수록 꽃밭마다 비싸져요"; House.CAVE -> "다섯에 둘은 28냥, 아니면 꽝"; House.BELL -> "3냥, 옆 칸의 집도 함께 벌어요"
    }
    fun name(g: Gear) = when (g) { Gear.HORSE -> "나무 말"; Gear.ARM -> "튼튼한 팔"; Gear.MAT -> "넓은 멍석"; Gear.SHOES -> "짚신"; Gear.PURSE -> "두둑한 주머니" }
    fun effect(g: Gear, n: Int) = when (g) { Gear.HORSE -> "말이 하나 늘어 넷이 돼요"; Gear.ARM -> "마당마다 윷을 ${n}번 더 던져요"; Gear.MAT -> "세게 던져도 멍석 밖으로 덜 나가요"; Gear.SHOES -> "빈 칸을 밟을 때마다 ${n}냥 더"; Gear.PURSE -> "끝나고 받는 엽전이 ${n * 20}% 늘어요" }
    fun name(s: Sticks) = when (s) { Sticks.BIRCH -> "자작나무 윷"; Sticks.PLUM -> "매화 윷"; Sticks.BAMBOO -> "대나무 윷"; Sticks.DATE -> "대추나무 윷"; Sticks.PINE -> "소나무 윷"; Sticks.LACQUER -> "옻칠 윷" }
    fun effect(s: Sticks) = s.house?.let { "첫 칸에 ${name(it)}${if (it == House.SMITH || it == House.INN || it == House.TOTEM) "이" else "가"} 있어요" } ?: "늘 쓰는 윷"
}
