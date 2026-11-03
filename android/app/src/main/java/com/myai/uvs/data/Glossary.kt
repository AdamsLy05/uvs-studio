package com.myai.uvs.data

data class Term(val en: String, val zh: String, val desc: String)
data class TermGroup(val title: String, val hint: String, val terms: List<Term>)

object Glossary {
    val GROUPS: List<TermGroup> = listOf(
        TermGroup(
            title = "景别（Subject 有多大）",
            hint = "画面里主体占多大。从远到近，情绪越来越强。",
            terms = listOf(
                Term("extreme-wide", "大远景", "人在画面里很小，主要交代环境和规模"),
                Term("wide", "远景", "人和环境都能看全，强调位置关系"),
                Term("full", "全景", "人物全身入画，动作看得完整"),
                Term("medium", "中景", "腰部或膝盖以上，最常用，像日常聊天时的距离"),
                Term("close-up", "特写", "怼到脸或某个局部，背景虚掉，用来表达情绪"),
                Term("extreme-close-up", "大特写", "只剩眼睛、手指这类细节，冲击力最强"),
            ),
        ),
        TermGroup(
            title = "运镜（镜头怎么动）",
            hint = "机位动不动、往哪动。",
            terms = listOf(
                Term("static", "固定机位", "镜头完全不动，画面靠人和环境自己演"),
                Term("pan", "摇镜（左右）", "机位不动，镜头左右转，像站着左右看"),
                Term("tilt", "摇镜（上下）", "机位不动，镜头上下转，常用于扫过一栋楼"),
                Term("dolly", "推轨", "整台摄影机往前或往后移动，有真实的空间感。注意和 zoom 不同"),
                Term("zoom", "变焦", "机位不动，只改焦距把画面拉近拉远，会比 dolly 平一点"),
                Term("handheld", "手持", "人拿着机器拍，有轻微晃动，纪实、紧张感强"),
                Term("orbit", "环绕", "绕主体转圈，突出人物或物体的立体感"),
            ),
        ),
        TermGroup(
            title = "光线（Lighting）",
            hint = "光硬不硬、从哪来、偏冷还是偏暖。",
            terms = listOf(
                Term("hard", "硬光", "影子边缘锐利，对比强，戏剧感"),
                Term("soft", "柔光", "影子过渡柔和，像阴天或加了柔光布，日常感"),
                Term("diffuse", "漫射", "几乎没有明显影子，均匀平淡"),
                Term("front", "正面光", "光从摄影机方向打来，脸亮但平"),
                Term("side", "侧光", "光从侧面来，一半亮一半暗，立体感强"),
                Term("back", "逆光", "光从主体背后打来，边缘发光、轮廓美，脸容易黑"),
                Term("top", "顶光", "光从上方下来，眼窝下巴有阴影，压迫或神秘"),
                Term("bottom", "底光", "光从下方上来，反常、诡异，恐怖片常用"),
                Term("warm", "暖调", "偏黄橙，像夕阳或灯泡"),
                Term("neutral", "中性", "接近肉眼所见"),
                Term("cool", "冷调", "偏蓝青，像清晨或凌晨"),
            ),
        ),
        TermGroup(
            title = "声音（Audio）",
            hint = "这一层最容易漏，但少了会明显觉得干。",
            terms = listOf(
                Term("ambience", "环境声", "场地本身的底噪，比如雨声、空调声、人群声"),
                Term("music", "配乐", "有旋律的背景音乐，负责情绪"),
                Term("sfx", "音效", "具体动作的声音，比如球鞋摩擦、关门、脚步"),
                Term("voice", "人声", "旁白、对白或有角色感的发声"),
            ),
        ),
        TermGroup(
            title = "主体类型（Subject kind）",
            hint = "你在拍的东西属于哪一类。",
            terms = listOf(
                Term("human", "人物", "真人出镜"),
                Term("animal", "动物", "猫狗鸟这类"),
                Term("object", "物品", "产品、食物、桌上的东西"),
                Term("creature", "幻想生物", "龙、外星人、拟人化角色"),
                Term("scenery", "风景", "没有人或物的主景，主要拍环境"),
                Term("abstract", "抽象画面", "光影、纹理、几何，没有具体对象"),
            ),
        ),
    )

    fun search(query: String): List<TermGroup> {
        val q = query.trim()
        if (q.isEmpty()) return GROUPS
        return GROUPS.mapNotNull { g ->
            val terms = g.terms.filter {
                it.en.contains(q, ignoreCase = true) || it.zh.contains(q) || it.desc.contains(q)
            }
            if (terms.isEmpty()) null else g.copy(terms = terms)
        }
    }
}
