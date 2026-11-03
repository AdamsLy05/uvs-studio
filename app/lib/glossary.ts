export type Term = { en: string; zh: string; desc: string };
export type TermGroup = { title: string; hint: string; terms: Term[] };

export const GLOSSARY: TermGroup[] = [
  {
    title: "景别（Subject 有多大）",
    hint: "画面里主体占多大。从远到近，情绪越来越强。",
    terms: [
      { en: "extreme-wide", zh: "大远景", desc: "人在画面里很小，主要交代环境和规模" },
      { en: "wide", zh: "远景", desc: "人和环境都能看全，强调位置关系" },
      { en: "full", zh: "全景", desc: "人物全身入画，动作看得完整" },
      { en: "medium", zh: "中景", desc: "腰部或膝盖以上，最常用，像日常聊天时的距离" },
      { en: "close-up", zh: "特写", desc: "怼到脸或某个局部，背景虚掉，用来表达情绪" },
      { en: "extreme-close-up", zh: "大特写", desc: "只剩眼睛、手指这类细节，冲击力最强" },
    ],
  },
  {
    title: "运镜（镜头怎么动）",
    hint: "机位动不动、往哪动。",
    terms: [
      { en: "static", zh: "固定机位", desc: "镜头完全不动，画面靠人和环境自己演" },
      { en: "pan", zh: "摇镜（左右）", desc: "机位不动，镜头左右转，像站着左右看" },
      { en: "tilt", zh: "摇镜（上下）", desc: "机位不动，镜头上下转，常用于扫过一栋楼" },
      { en: "dolly", zh: "推轨", desc: "整台摄影机往前或往后移动，有真实的空间感。注意和 zoom 不同" },
      { en: "zoom", zh: "变焦", desc: "机位不动，只改焦距把画面拉近拉远，会比 dolly 平一点" },
      { en: "handheld", zh: "手持", desc: "人拿着机器拍，有轻微晃动，纪实、紧张感强" },
      { en: "orbit", zh: "环绕", desc: "绕主体转圈，突出人物或物体的立体感" },
    ],
  },
  {
    title: "光线（Lighting）",
    hint: "光硬不硬、从哪来、偏冷还是偏暖。",
    terms: [
      { en: "hard", zh: "硬光", desc: "影子边缘锐利，对比强，戏剧感" },
      { en: "soft", zh: "柔光", desc: "影子过渡柔和，像阴天或加了柔光布，日常感" },
      { en: "diffuse", zh: "漫射", desc: "几乎没有明显影子，均匀平淡" },
      { en: "front", zh: "正面光", desc: "光从摄影机方向打来，脸亮但平" },
      { en: "side", zh: "侧光", desc: "光从侧面来，一半亮一半暗，立体感强" },
      { en: "back", zh: "逆光", desc: "光从主体背后打来，边缘发光、轮廓美，脸容易黑" },
      { en: "top", zh: "顶光", desc: "光从上方下来，眼窝下巴有阴影，压迫或神秘" },
      { en: "bottom", zh: "底光", desc: "光从下方上来，反常、诡异，恐怖片常用" },
      { en: "warm", zh: "暖调", desc: "偏黄橙，像夕阳或灯泡" },
      { en: "neutral", zh: "中性", desc: "接近肉眼所见" },
      { en: "cool", zh: "冷调", desc: "偏蓝青，像清晨或凌晨" },
    ],
  },
  {
    title: "声音（Audio）",
    hint: "这一层最容易漏，但少了会明显觉得干。",
    terms: [
      { en: "ambience", zh: "环境声", desc: "场地本身的底噪，比如雨声、空调声、人群声" },
      { en: "music", zh: "配乐", desc: "有旋律的背景音乐，负责情绪" },
      { en: "sfx", zh: "音效", desc: "具体动作的声音，比如球鞋摩擦、关门、脚步" },
      { en: "voice", zh: "人声", desc: "旁白、对白或有角色感的发声" },
    ],
  },
  {
    title: "主体类型（Subject kind）",
    hint: "你在拍的东西属于哪一类。",
    terms: [
      { en: "human", zh: "人物", desc: "真人出镜" },
      { en: "animal", zh: "动物", desc: "猫狗鸟这类" },
      { en: "object", zh: "物品", desc: "产品、食物、桌上的东西" },
      { en: "creature", zh: "幻想生物", desc: "龙、外星人、拟人化角色" },
      { en: "scenery", zh: "风景", desc: "没有人或物的主景，主要拍环境" },
      { en: "abstract", zh: "抽象画面", desc: "光影、纹理、几何，没有具体对象" },
    ],
  },
];
