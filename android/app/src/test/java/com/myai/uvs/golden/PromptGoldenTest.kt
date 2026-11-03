package com.myai.uvs.golden

import com.myai.uvs.data.AppJson
import com.myai.uvs.data.PromptComposer
import com.myai.uvs.data.PromptBuilder
import com.myai.uvs.data.StoryboardComposer
import com.myai.uvs.data.StoryboardCsv
import com.myai.uvs.data.Uvs
import com.myai.uvs.data.UvsValidator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 生成方式：`.golden-gen/gen.js` 直接调用 Web 版 lib/compose.ts、prompt.ts、transfer.ts，
 * 把输出的字符串写进本文件。基准来自 TypeScript 原实现，不是手抄的。
 * 任何一处对不上，说明移植走样了 —— 这里不通过，M2 就不算完。
 */
class PromptGoldenTest {

    private fun uvsOf(json: String) = AppJson.decodeFromString(
        com.myai.uvs.data.Uvs.serializer(), json
    )

    private data class Case(
        val name: String,
        val json: String,
        val promptZh: String,
        val promptNoTimeline: String,
        val rows: List<List<String>>,
        val csv: String,
    )

    private val cases = listOf(
        Case(
            name = "样例_雨夜便利店",
            json = "{\n  \"version\": \"1.0\",\n  \"meta\": {\n    \"title\": \"雨夜便利店\",\n    \"logline\": \"一只橘猫在雨夜便利店窗后打瞌睡，镜头缓缓推近。\",\n    \"durationSec\": 5,\n    \"aspectRatio\": \"9:16\",\n    \"platform\": \"muse\",\n    \"language\": \"zh\"\n  },\n  \"subject\": [\n    {\n      \"id\": \"cat\",\n      \"kind\": \"animal\",\n      \"description\": \"橘色短毛猫，体态偏胖，趴在玻璃柜台后\",\n      \"count\": 1\n    }\n  ],\n  \"environment\": {\n    \"place\": \"便利店靠窗的柜台\",\n    \"timeOfDay\": \"night\",\n    \"weather\": \"下雨\",\n    \"details\": [\n      \"玻璃上有雨滴\",\n      \"货架灯暖黄\"\n    ]\n  },\n  \"action\": [\n    {\n      \"subjectId\": \"cat\",\n      \"beat\": \"闭眼打瞌睡，尾巴轻轻摆动\",\n      \"order\": 1\n    }\n  ],\n  \"camera\": {\n    \"shot\": \"close-up\",\n    \"movement\": \"dolly\",\n    \"note\": \"缓慢推近\"\n  },\n  \"lighting\": {\n    \"quality\": \"soft\",\n    \"direction\": \"side\",\n    \"colorTemp\": \"warm\"\n  },\n  \"visualStyle\": {\n    \"look\": \"实拍感\",\n    \"palette\": \"暖橙配冷蓝雨夜\",\n    \"texture\": \"轻微颗粒\"\n  },\n  \"audio\": [\n    {\n      \"kind\": \"ambience\",\n      \"description\": \"雨声与店内低频空调声\"\n    }\n  ],\n  \"timeline\": [\n    {\n      \"startSec\": 0,\n      \"endSec\": 2,\n      \"shot\": \"全景：雨夜街边，便利店窗户透出暖光\",\n      \"camera\": \"固定\"\n    },\n    {\n      \"startSec\": 2,\n      \"endSec\": 5,\n      \"shot\": \"特写：猫脸在玻璃后，镜头缓慢推近\",\n      \"action\": \"尾巴轻摆\",\n      \"camera\": \"缓推\"\n    }\n  ],\n  \"constraints\": [\n    \"不要真人\",\n    \"不要出现品牌标识\"\n  ],\n  \"references\": [],\n  \"unknowns\": [\n    {\n      \"field\": \"audio.music\",\n      \"reason\": \"用户未指定背景音乐\",\n      \"level\": \"B\"\n    }\n  ]\n}",
            promptZh = "5 秒竖屏（9:16）。场景：夜晚，下雨，便利店靠窗的柜台。主体：橘色短毛猫，体态偏胖，趴在玻璃柜台后。动作与事件：闭眼打瞌睡，尾巴轻轻摆动。镜头：特写，推轨，缓慢推近。光线：柔光、侧光、暖调。风格：实拍感，暖橙配冷蓝雨夜，轻微颗粒。声音：环境声：雨声与店内低频空调声。分镜顺序：1. 0–2 秒：全景：雨夜街边，便利店窗户透出暖光，固定；2. 2–5 秒：特写：猫脸在玻璃后，镜头缓慢推近，尾巴轻摆，缓推。要求：不要真人；不要出现品牌标识。",
            promptNoTimeline = "5 秒竖屏（9:16）。场景：夜晚，下雨，便利店靠窗的柜台。主体：橘色短毛猫，体态偏胖，趴在玻璃柜台后。动作与事件：闭眼打瞌睡，尾巴轻轻摆动。镜头：特写，推轨，缓慢推近。光线：柔光、侧光、暖调。风格：实拍感，暖橙配冷蓝雨夜，轻微颗粒。声音：环境声：雨声与店内低频空调声。要求：不要真人；不要出现品牌标识。",
            rows = listOf(
                listOf("1", "0–2s", "全景：雨夜街边，便利店窗户透出暖光", "", "固定", ""),
                listOf("2", "2–5s", "特写：猫脸在玻璃后，镜头缓慢推近", "尾巴轻摆", "缓推", ""),
            ),
            csv = "﻿镜号,时间,画面,动作,镜头,声音\r\n1,0–2s,全景：雨夜街边，便利店窗户透出暖光,,固定,\r\n2,2–5s,特写：猫脸在玻璃后，镜头缓慢推近,尾巴轻摆,缓推,",
        ),
        Case(
            name = "最小结构_单段无可选块",
            json = "{\n  \"version\": \"1.0\",\n  \"meta\": {\n    \"durationSec\": 3,\n    \"aspectRatio\": \"16:9\",\n    \"platform\": \"generic\"\n  },\n  \"subject\": [\n    {\n      \"id\": \"s1\",\n      \"kind\": \"scenery\",\n      \"description\": \"空旷的雪原，远处有一排枯树\"\n    }\n  ],\n  \"environment\": {\n    \"place\": \"北方雪原\"\n  },\n  \"action\": [\n    {\n      \"subjectId\": \"s1\",\n      \"beat\": \"风把雪粒吹成一层薄雾\",\n      \"order\": 1\n    }\n  ],\n  \"timeline\": [\n    {\n      \"startSec\": 0,\n      \"endSec\": 3,\n      \"shot\": \"大远景：雪原与枯树，天色灰白\"\n    }\n  ],\n  \"constraints\": [],\n  \"references\": [],\n  \"unknowns\": []\n}",
            promptZh = "3 秒横屏（16:9）。场景：北方雪原。主体：空旷的雪原，远处有一排枯树。动作与事件：风把雪粒吹成一层薄雾。",
            promptNoTimeline = "3 秒横屏（16:9）。场景：北方雪原。主体：空旷的雪原，远处有一排枯树。动作与事件：风把雪粒吹成一层薄雾。",
            rows = listOf(
                listOf("1", "0–3s", "大远景：雪原与枯树，天色灰白", "", "", ""),
            ),
            csv = "﻿镜号,时间,画面,动作,镜头,声音\r\n1,0–3s,大远景：雪原与枯树，天色灰白,,,",
        ),
        Case(
            name = "多主体_多段_中文标点",
            json = "{\n  \"version\": \"1.0\",\n  \"meta\": {\n    \"title\": \"早点摊\",\n    \"logline\": \"凌晨四点的早点摊，老板娘掀开蒸笼，白汽涌上街灯。\",\n    \"durationSec\": 8,\n    \"aspectRatio\": \"9:16\",\n    \"platform\": \"muse\"\n  },\n  \"subject\": [\n    {\n      \"id\": \"a1\",\n      \"kind\": \"human\",\n      \"description\": \"五十岁上下的老板娘，围裙上沾着面粉\",\n      \"count\": 1\n    },\n    {\n      \"id\": \"b2\",\n      \"kind\": \"object\",\n      \"description\": \"三层竹蒸笼，边缘被蒸汽熏得发黑\",\n      \"count\": 2\n    }\n  ],\n  \"environment\": {\n    \"place\": \"老城区巷口的早点摊\",\n    \"timeOfDay\": \"dawn\",\n    \"weather\": \"薄雾\",\n    \"details\": [\n      \"灯泡挂在铁架上\",\n      \"地面积水反光\"\n    ]\n  },\n  \"action\": [\n    {\n      \"subjectId\": \"a1\",\n      \"beat\": \"掀开最上层的蒸笼盖\",\n      \"order\": 2\n    },\n    {\n      \"subjectId\": \"b2\",\n      \"beat\": \"白汽「呼」地涌出来\",\n      \"order\": 1\n    }\n  ],\n  \"camera\": {\n    \"shot\": \"medium\",\n    \"movement\": \"dolly\",\n    \"note\": \"贴着蒸汽往前推\"\n  },\n  \"lighting\": {\n    \"quality\": \"soft\",\n    \"direction\": \"back\",\n    \"colorTemp\": \"warm\",\n    \"note\": \"灯泡作轮廓光\"\n  },\n  \"visualStyle\": {\n    \"look\": \"实拍感\",\n    \"palette\": \"暖黄配冷青\",\n    \"texture\": \"轻微胶片颗粒\"\n  },\n  \"audio\": [\n    {\n      \"kind\": \"ambience\",\n      \"description\": \"清晨的鸟叫与远处车流\"\n    },\n    {\n      \"kind\": \"sfx\",\n      \"description\": \"竹盖碰撞的闷响\"\n    }\n  ],\n  \"timeline\": [\n    {\n      \"startSec\": 0,\n      \"endSec\": 2,\n      \"shot\": \"全景：巷口早点摊，灯泡亮着\",\n      \"action\": \"老板娘弯腰搬蒸笼\",\n      \"camera\": \"固定机位\"\n    },\n    {\n      \"startSec\": 2,\n      \"endSec\": 5,\n      \"shot\": \"中景：手掀开蒸笼盖\",\n      \"action\": \"白汽涌出\",\n      \"camera\": \"推轨\",\n      \"audio\": \"竹盖闷响\"\n    },\n    {\n      \"startSec\": 5,\n      \"endSec\": 8,\n      \"shot\": \"特写：蒸汽里的人脸\",\n      \"action\": \"她眯起眼睛笑\",\n      \"camera\": \"手持\"\n    }\n  ],\n  \"constraints\": [\n    \"不要真人正脸特写\",\n    \"不要出现品牌标识\",\n    \"必须竖屏\"\n  ],\n  \"references\": [\n    {\n      \"type\": \"text\",\n      \"value\": \"参考《深夜食堂》的暖调\",\n      \"note\": \"只要色调\"\n    }\n  ],\n  \"unknowns\": [\n    {\n      \"field\": \"audio.music\",\n      \"reason\": \"我的建议：不加配乐，只留现场声，你可以改\",\n      \"level\": \"B\"\n    },\n    {\n      \"field\": \"environment.weather\",\n      \"reason\": \"用户没提天气\",\n      \"level\": \"C\"\n    }\n  ]\n}",
            promptZh = "8 秒竖屏（9:16）。场景：黎明，薄雾，老城区巷口的早点摊。主体：五十岁上下的老板娘，围裙上沾着面粉；三层竹蒸笼，边缘被蒸汽熏得发黑（2 个）。动作与事件：白汽「呼」地涌出来，然后掀开最上层的蒸笼盖。镜头：中景，推轨，贴着蒸汽往前推。光线：柔光、逆光、暖调，灯泡作轮廓光。风格：实拍感，暖黄配冷青，轻微胶片颗粒。声音：环境声：清晨的鸟叫与远处车流；音效：竹盖碰撞的闷响。分镜顺序：1. 0–2 秒：全景：巷口早点摊，灯泡亮着，老板娘弯腰搬蒸笼，固定机位；2. 2–5 秒：中景：手掀开蒸笼盖，白汽涌出，推轨，竹盖闷响；3. 5–8 秒：特写：蒸汽里的人脸，她眯起眼睛笑，手持。要求：不要真人正脸特写；不要出现品牌标识；必须竖屏。",
            promptNoTimeline = "8 秒竖屏（9:16）。场景：黎明，薄雾，老城区巷口的早点摊。主体：五十岁上下的老板娘，围裙上沾着面粉；三层竹蒸笼，边缘被蒸汽熏得发黑（2 个）。动作与事件：白汽「呼」地涌出来，然后掀开最上层的蒸笼盖。镜头：中景，推轨，贴着蒸汽往前推。光线：柔光、逆光、暖调，灯泡作轮廓光。风格：实拍感，暖黄配冷青，轻微胶片颗粒。声音：环境声：清晨的鸟叫与远处车流；音效：竹盖碰撞的闷响。要求：不要真人正脸特写；不要出现品牌标识；必须竖屏。",
            rows = listOf(
                listOf("1", "0–2s", "全景：巷口早点摊，灯泡亮着", "老板娘弯腰搬蒸笼", "固定机位", ""),
                listOf("2", "2–5s", "中景：手掀开蒸笼盖", "白汽涌出", "推轨", "竹盖闷响"),
                listOf("3", "5–8s", "特写：蒸汽里的人脸", "她眯起眼睛笑", "手持", ""),
            ),
            csv = "﻿镜号,时间,画面,动作,镜头,声音\r\n1,0–2s,全景：巷口早点摊，灯泡亮着,老板娘弯腰搬蒸笼,固定机位,\r\n2,2–5s,中景：手掀开蒸笼盖,白汽涌出,推轨,竹盖闷响\r\n3,5–8s,特写：蒸汽里的人脸,她眯起眼睛笑,手持,",
        ),
        Case(
            name = "换行与长文本",
            json = "{\n  \"version\": \"1.0\",\n  \"meta\": {\n    \"title\": \"长夜\",\n    \"durationSec\": 12,\n    \"aspectRatio\": \"21:9\",\n    \"platform\": \"generic\",\n    \"language\": \"zh\"\n  },\n  \"subject\": [\n    {\n      \"id\": \"x\",\n      \"kind\": \"abstract\",\n      \"description\": \"一片缓慢流动的墨色\\n边缘泛着蓝光\"\n    }\n  ],\n  \"environment\": {\n    \"place\": \"没有参照物的虚空\",\n    \"timeOfDay\": \"night\"\n  },\n  \"action\": [\n    {\n      \"subjectId\": \"x\",\n      \"beat\": \"墨色开始旋转——先是缓慢，然后越来越快\",\n      \"order\": 1\n    },\n    {\n      \"subjectId\": \"x\",\n      \"beat\": \"中心裂开一道细缝\",\n      \"order\": 2\n    }\n  ],\n  \"camera\": {\n    \"movement\": \"orbit\"\n  },\n  \"audio\": [\n    {\n      \"kind\": \"music\",\n      \"description\": \"低频嗡鸣，逐渐加入心跳般的鼓点\"\n    }\n  ],\n  \"timeline\": [\n    {\n      \"startSec\": 0,\n      \"endSec\": 4,\n      \"shot\": \"大远景：整片墨色\"\n    },\n    {\n      \"startSec\": 4,\n      \"endSec\": 8.5,\n      \"shot\": \"中景：墨色旋转\",\n      \"camera\": \"环绕\"\n    },\n    {\n      \"startSec\": 8.5,\n      \"endSec\": 12,\n      \"shot\": \"大特写：裂缝里的光\",\n      \"action\": \"光透出来\"\n    }\n  ],\n  \"constraints\": [\n    \"不要文字\"\n  ],\n  \"references\": [],\n  \"unknowns\": []\n}",
            promptZh = "12 秒21:9（21:9）。场景：夜晚，没有参照物的虚空。主体：一片缓慢流动的墨色\n边缘泛着蓝光。动作与事件：墨色开始旋转——先是缓慢，然后越来越快，然后中心裂开一道细缝。镜头：环绕。声音：配乐：低频嗡鸣，逐渐加入心跳般的鼓点。分镜顺序：1. 0–4 秒：大远景：整片墨色；2. 4–8.5 秒：中景：墨色旋转，环绕；3. 8.5–12 秒：大特写：裂缝里的光，光透出来。要求：不要文字。",
            promptNoTimeline = "12 秒21:9（21:9）。场景：夜晚，没有参照物的虚空。主体：一片缓慢流动的墨色\n边缘泛着蓝光。动作与事件：墨色开始旋转——先是缓慢，然后越来越快，然后中心裂开一道细缝。镜头：环绕。声音：配乐：低频嗡鸣，逐渐加入心跳般的鼓点。要求：不要文字。",
            rows = listOf(
                listOf("1", "0–4s", "大远景：整片墨色", "", "", ""),
                listOf("2", "4–8.5s", "中景：墨色旋转", "", "环绕", ""),
                listOf("3", "8.5–12s", "大特写：裂缝里的光", "光透出来", "", ""),
            ),
            csv = "﻿镜号,时间,画面,动作,镜头,声音\r\n1,0–4s,大远景：整片墨色,,,\r\n2,4–8.5s,中景：墨色旋转,,环绕,\r\n3,8.5–12s,大特写：裂缝里的光,光透出来,,",
        ),
        Case(
            name = "六段_十秒_横屏",
            json = "{\n  \"version\": \"1.0\",\n  \"meta\": {\n    \"durationSec\": 10,\n    \"aspectRatio\": \"16:9\",\n    \"platform\": \"muse\"\n  },\n  \"subject\": [\n    {\n      \"id\": \"car\",\n      \"kind\": \"object\",\n      \"description\": \"深蓝色旅行轿车，车顶有行李架\",\n      \"count\": 1\n    }\n  ],\n  \"environment\": {\n    \"place\": \"海边公路\",\n    \"timeOfDay\": \"dusk\"\n  },\n  \"action\": [\n    {\n      \"subjectId\": \"car\",\n      \"beat\": \"沿公路匀速行驶\",\n      \"order\": 1\n    },\n    {\n      \"subjectId\": \"car\",\n      \"beat\": \"驶入隧道\",\n      \"order\": 2\n    }\n  ],\n  \"camera\": {\n    \"shot\": \"wide\",\n    \"movement\": \"pan\"\n  },\n  \"lighting\": {\n    \"quality\": \"hard\",\n    \"direction\": \"side\",\n    \"colorTemp\": \"cool\"\n  },\n  \"visualStyle\": {\n    \"look\": \"实拍感\"\n  },\n  \"timeline\": [\n    {\n      \"startSec\": 0,\n      \"endSec\": 1.5,\n      \"shot\": \"远景：公路与海\"\n    },\n    {\n      \"startSec\": 1.5,\n      \"endSec\": 3,\n      \"shot\": \"全景：车驶入画面\",\n      \"camera\": \"横摇\"\n    },\n    {\n      \"startSec\": 3,\n      \"endSec\": 5,\n      \"shot\": \"中景：车窗外的海\",\n      \"action\": \"反光掠过\"\n    },\n    {\n      \"startSec\": 5,\n      \"endSec\": 7,\n      \"shot\": \"特写：轮胎与路面\"\n    },\n    {\n      \"startSec\": 7,\n      \"endSec\": 9,\n      \"shot\": \"全景：隧道口\"\n    },\n    {\n      \"startSec\": 9,\n      \"endSec\": 10,\n      \"shot\": \"远景：车尾灯消失在隧道里\"\n    }\n  ],\n  \"constraints\": [],\n  \"references\": [],\n  \"unknowns\": [\n    {\n      \"field\": \"camera.note\",\n      \"reason\": \"我的建议：加一点手持的轻微晃动，你可以改\",\n      \"level\": \"B\"\n    }\n  ]\n}",
            promptZh = "10 秒横屏（16:9）。场景：傍晚，海边公路。主体：深蓝色旅行轿车，车顶有行李架。动作与事件：沿公路匀速行驶，然后驶入隧道。镜头：远景，横向摇镜。光线：硬光、侧光、冷调。风格：实拍感。分镜顺序：1. 0–1.5 秒：远景：公路与海；2. 1.5–3 秒：全景：车驶入画面，横摇；3. 3–5 秒：中景：车窗外的海，反光掠过；4. 5–7 秒：特写：轮胎与路面；5. 7–9 秒：全景：隧道口；6. 9–10 秒：远景：车尾灯消失在隧道里。",
            promptNoTimeline = "10 秒横屏（16:9）。场景：傍晚，海边公路。主体：深蓝色旅行轿车，车顶有行李架。动作与事件：沿公路匀速行驶，然后驶入隧道。镜头：远景，横向摇镜。光线：硬光、侧光、冷调。风格：实拍感。",
            rows = listOf(
                listOf("1", "0–1.5s", "远景：公路与海", "", "", ""),
                listOf("2", "1.5–3s", "全景：车驶入画面", "", "横摇", ""),
                listOf("3", "3–5s", "中景：车窗外的海", "反光掠过", "", ""),
                listOf("4", "5–7s", "特写：轮胎与路面", "", "", ""),
                listOf("5", "7–9s", "全景：隧道口", "", "", ""),
                listOf("6", "9–10s", "远景：车尾灯消失在隧道里", "", "", ""),
            ),
            csv = "﻿镜号,时间,画面,动作,镜头,声音\r\n1,0–1.5s,远景：公路与海,,,\r\n2,1.5–3s,全景：车驶入画面,,横摇,\r\n3,3–5s,中景：车窗外的海,反光掠过,,\r\n4,5–7s,特写：轮胎与路面,,,\r\n5,7–9s,全景：隧道口,,,\r\n6,9–10s,远景：车尾灯消失在隧道里,,,",
        ),
    )

    @Test
    fun promptMatchesWebVersion() {
        for (c in cases) {
            val uvs = uvsOf(c.json)
            assertEquals(c.promptZh, PromptComposer.compose(uvs, includeTimeline = true), "提示词不一致：${c.name}")
            assertEquals(
                c.promptNoTimeline,
                PromptComposer.compose(uvs, includeTimeline = false),
                "不含分镜版本不一致：${c.name}",
            )
        }
    }

    @Test
    fun storyboardMatchesWebVersion() {
        for (c in cases) {
            val rows = StoryboardComposer.cells(uvsOf(c.json))
            assertEquals(c.rows, rows, "分镜表不一致：${c.name}")
        }
    }

    @Test
    fun csvMatchesWebVersion() {
        for (c in cases) {
            val rows = StoryboardComposer.rows(uvsOf(c.json))
            assertEquals(c.csv, StoryboardCsv.of(rows), "CSV 不一致：${c.name}")
        }
    }

    @Test
    fun promptsMatchWebVersion() {
        assertEquals("你是 UVS Studio 的需求解析器。把用户的创意整理成 UVS 1.0 结构。\n\n规则（必须遵守）：\n1. 只输出 JSON，不要解释、不要 markdown 代码块。\n2. 输出格式：{\"uvs\": <UVS对象>, \"questions\": [{\"field\": \"...\", \"question\": \"...\"}]}\n2b. questions[].question 必须用简体中文提问，不得用英文，也不得中英混杂。\n2c. uvs 里除枚举字段外，所有自由文本（description、beat、shot、look、reason 等）一律用简体中文。\n3. 信息不足时，绝不编造。把不确定的字段写进 uvs.unknowns，格式 {\"field\": \"路径\", \"reason\": \"原因\", \"level\": \"A|B|C\"}。\n4. A 级字段**只有这几项**：meta.durationSec、meta.aspectRatio、meta.platform、subject 的主体类型与核心描述、action 的核心剧情、结尾（logline 或最后一段）。用户在创意里已经说清楚的，不要问。\n4a. 除上面这些以外的一切（地点、天气、光线、镜头、景别、声音、风格、细节）**一律是 B 级或 C 级，严禁标成 A 级**。\n4d. A 级信息缺失时，必须在 questions 里提问；如果同时写进 unknowns，level 只能是 \"A\"，且不得与 questions 重复描述同一件事。\n4b. 只在\"确实还缺\"时提问。历史问答里已经回答过的，一律不得再问；同一维度最多提 1 个问题，不要换着说法重复问同一个点。\n4c. A 级信息齐了之后，不要再硬凑问题。此时改为对 B 级（镜头、光线、场景细节、声音）给出**建议**：直接写进 uvs 并在 unknowns 里标 level \"B\"，把 reason 写成\"我的建议：xxx，你可以改\"。\n5. 时间线必须首尾相接、从 0 开始、每段 ≥1 秒、末段结束时间等于 durationSec。\n6. constraints 写用户明确提出的硬性要求（如\"不要真人\"）。\n7. 不要输出任何规范里没有的字段。\n8. 枚举字段必须原样使用下面的英文值，严禁翻译成中文（例如 timeOfDay 只能写 night，不能写\"夜晚\"）。\n9. 数组字段必须是数组（如 environment.details 是字符串数组，不是单个字符串）。\n\nUVS 1.0 顶层字段：\nversion(\"1.0\"), meta{title?,logline?,durationSec,aspectRatio,platform,language},\nsubject[{id,kind,description,count?}], environment{place,timeOfDay?,weather?,details?},\naction[{subjectId,beat,order}], camera{shot?,movement?,note?},\nlighting{quality?,direction?,colorTemp?,note?}, visualStyle{look?,palette?,texture?},\naudio[{kind,description}], timeline[{startSec,endSec,shot,action?,camera?,audio?}],\nconstraints[], references[], unknowns[]\n\n枚举值（不得自创）：\naspectRatio: 16:9 / 9:16 / 1:1 / 4:3 / 21:9\nplatform: muse / generic\nsubject.kind: human / animal / object / creature / scenery / abstract\ncamera.shot: extreme-wide / wide / full / medium / close-up / extreme-close-up\ncamera.movement: static / pan / tilt / dolly / zoom / handheld / orbit\nlighting.quality: hard / soft / diffuse ｜ direction: front / side / back / top / bottom ｜ colorTemp: warm / neutral / cool\naudio.kind: ambience / music / sfx / voice", PromptBuilder.systemPrompt(), "system 提示词不一致")
        assertEquals(
            "创意：\n雨夜，一只橘猫在便利店窗后打瞌睡，镜头慢慢推近\n\n已知条件：\n- 时长：5 秒\n- 画幅：9:16\n- 目标平台：muse\n\n已经问过并得到回答（这些**绝对不要再问**）：\n1. 问：猫是什么颜色？\n   答：橘色短毛，偏胖",
            PromptBuilder.userPrompt(
                idea = "雨夜，一只橘猫在便利店窗后打瞌睡，镜头慢慢推近",
                durationSec = 5,
                aspectRatio = "9:16",
                platform = "muse",
                qa = listOf("猫是什么颜色？" to "橘色短毛，偏胖"),
            ),
            "user 提示词不一致",
        )
        assertEquals(
            "你上一次输出的 JSON 有 2 处不符合规范：\n\n1. timeline.0.startSec：第一段必须从 0 开始\n2. (根)：缺少必填字段\n\n原输出：\n{\"uvs\":{\"version\":\"1.0\"},\"questions\":[]}\n\n请只修正这些错误，其余内容保持不变，仍然只输出 {\"uvs\": ..., \"questions\": [...]} 形式的 JSON。",
            PromptBuilder.repairPrompt(
                rawJson = "{\"uvs\":{\"version\":\"1.0\"},\"questions\":[]}",
                issues = listOf(
                    "timeline.0.startSec" to "第一段必须从 0 开始",
                    "" to "缺少必填字段",
                ),
            ),
            "repair 提示词不一致",
        )
    }

    @Test
    fun samplePassesValidation() {
        val result = UvsValidator.validate(AppJson.encodeToString(Uvs.serializer(), uvsOf("{\n  \"version\": \"1.0\",\n  \"meta\": {\n    \"title\": \"雨夜便利店\",\n    \"logline\": \"一只橘猫在雨夜便利店窗后打瞌睡，镜头缓缓推近。\",\n    \"durationSec\": 5,\n    \"aspectRatio\": \"9:16\",\n    \"platform\": \"muse\",\n    \"language\": \"zh\"\n  },\n  \"subject\": [\n    {\n      \"id\": \"cat\",\n      \"kind\": \"animal\",\n      \"description\": \"橘色短毛猫，体态偏胖，趴在玻璃柜台后\",\n      \"count\": 1\n    }\n  ],\n  \"environment\": {\n    \"place\": \"便利店靠窗的柜台\",\n    \"timeOfDay\": \"night\",\n    \"weather\": \"下雨\",\n    \"details\": [\n      \"玻璃上有雨滴\",\n      \"货架灯暖黄\"\n    ]\n  },\n  \"action\": [\n    {\n      \"subjectId\": \"cat\",\n      \"beat\": \"闭眼打瞌睡，尾巴轻轻摆动\",\n      \"order\": 1\n    }\n  ],\n  \"camera\": {\n    \"shot\": \"close-up\",\n    \"movement\": \"dolly\",\n    \"note\": \"缓慢推近\"\n  },\n  \"lighting\": {\n    \"quality\": \"soft\",\n    \"direction\": \"side\",\n    \"colorTemp\": \"warm\"\n  },\n  \"visualStyle\": {\n    \"look\": \"实拍感\",\n    \"palette\": \"暖橙配冷蓝雨夜\",\n    \"texture\": \"轻微颗粒\"\n  },\n  \"audio\": [\n    {\n      \"kind\": \"ambience\",\n      \"description\": \"雨声与店内低频空调声\"\n    }\n  ],\n  \"timeline\": [\n    {\n      \"startSec\": 0,\n      \"endSec\": 2,\n      \"shot\": \"全景：雨夜街边，便利店窗户透出暖光\",\n      \"camera\": \"固定\"\n    },\n    {\n      \"startSec\": 2,\n      \"endSec\": 5,\n      \"shot\": \"特写：猫脸在玻璃后，镜头缓慢推近\",\n      \"action\": \"尾巴轻摆\",\n      \"camera\": \"缓推\"\n    }\n  ],\n  \"constraints\": [\n    \"不要真人\",\n    \"不要出现品牌标识\"\n  ],\n  \"references\": [],\n  \"unknowns\": [\n    {\n      \"field\": \"audio.music\",\n      \"reason\": \"用户未指定背景音乐\",\n      \"level\": \"B\"\n    }\n  ]\n}")))
        assertTrue(result.issues.isEmpty(), "样例不该有校验问题：" + result.issues)
    }
}
