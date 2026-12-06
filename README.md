# Backrooms Escape — 2D Top-Down Dungeon Crawler

![HUST](https://img.shields.io/badge/HUST-Bách%20Khoa%20Hà%20Nội-A31E22?style=flat)
![Course](https://img.shields.io/badge/Course-IT3080%20(K70)-1E3A8A?style=flat)
![Java](https://img.shields.io/badge/Java-17%2B-orange?logo=openjdk&logoColor=white)
![UI](https://img.shields.io/badge/GUI-Java%20Swing%20%2F%20AWT-blue)
![Dependencies](https://img.shields.io/badge/Dependencies-None%20(Pure%20JDK)-brightgreen)
![Architecture](https://img.shields.io/badge/Architecture-OOP%20%7C%20Data--Driven-purple)

Một tựa game hành động sinh tồn **2D Top-Down Objective / Escape Crawler** lấy cảm hứng từ bối cảnh **The Backrooms**, được xây dựng hoàn toàn bằng **Java thuần (Java Swing / AWT / Java Sound API)** theo hướng lập trình hướng đối tượng (OOP) mà không sử dụng thư viện hay game engine bên ngoài.

---

## Mục lục

- [Tổng quan gameplay](#tổng-quan-gameplay)
- [Các tầng chơi & Hệ thống Boss](#các-tầng-chơi--hệ-thống-boss)
- [Hệ thống chiến đấu, Vũ khí & Vật phẩm](#hệ-thống-chiến-đấu-vũ-khí--vật-phẩm)
- [Điều khiển](#điều-khiển)
- [Kiến trúc & Cấu trúc thư mục](#kiến-trúc--cấu-trúc-thư-mục)
- [Hướng dẫn cài đặt & Chạy game](#hướng-dẫn-cài-đặt--chạy-game)
- [Đội ngũ phát triển](#đội-ngũ-phát-triển)

---

## Tổng quan gameplay

Người chơi bị mắc kẹt trong không gian phi tuyến tính của **The Backrooms** và phải vượt qua **3 tầng** được sinh bản đồ ngẫu nhiên (procedural room graph) để thoát ra ngoài:

1. **Khám phá & Thu thập**: Di chuyển qua các phòng, lục soát tủ/thùng đồ (`E`) để tìm đạn dược, hồi máu, giáp, thuốc hỗ trợ và các hồ sơ tài liệu (lore notes).
2. **Hoàn thành mục tiêu tầng**: Tìm đủ **3 vật phẩm/mục tiêu khóa** của mỗi tầng để mở cửa **Phòng Boss**.
3. **Đánh bại Boss & Chuyển tầng**: Hạ gục Boss của Tầng 1 và Tầng 2 để nhận vũ khí nâng cấp và mở cổng dịch chuyển sang tầng tiếp theo. Ở Tầng 3, tiêu diệt **Duller** và bước vào cổng thoát để chiến thắng.

---

## Các tầng chơi & Hệ thống Boss

| Tầng | Bối cảnh | Quái vật (Creeps) | Cơ chế môi trường | Boss & Phần thưởng |
| :--- | :--- | :--- | :--- | :--- |
| **Tầng 1** | **The Lobby** (Level 0) | Howler | Bóng tối & bóng ma Smiler rình rập khi mất ánh sáng | **The Fluorescent Sovereign** (320 HP) — Charge Dash, Lunge Bite, cuồng nộ dưới 50% HP.<br>**Thưởng**: *Shotgun* |
| **Tầng 2** | **Pipe Dreams** (Level 2) | Wretch, Deathmoth, Scald-Hound, Clump | Van hơi nước (Steam Vent) phun nhiệt định kỳ & khí độc nhiễm khuẩn (Infection) | **The Boiler Cathedral** (320 HP) — Đạn axit đón đầu, vũng axit làm chậm, Boiler Surge, Acid Explosion, tách đôi thành 2 **Twin Minion** dưới 38% HP (kích hoạt Frenzy khi còn 1 con).<br>**Thưởng**: *AK-47* |
| **Tầng 3** | **The Office** (Level 3) | Clump, thí nghiệm trong buồng chứa (Specimen Containers) | Khu thí nghiệm với buồng mẫu vật có thể tương tác/vỡ & các phòng văn phòng nhiều vật cản | **Duller** (360 HP) — Lặn vào tường chu vi, Shadow Slash, Phantom Lunge, kéo người chơi về tường bằng **Wall Snatch** (nhấn liên tục `SPACE` / `E` hoặc dùng Almond Water để thoát), lộ điểm yếu `EXPOSED` nhận ×1.30 sát thương. |

---

## Hệ thống chiến đấu, Vũ khí & Vật phẩm

### Chỉ số & Cơ chế nhân vật
- **Máu & Giáp**: `100 HP` tối đa · `30 Armor` khởi điểm (tối đa `100 Armor`). Giáp hấp thụ sát thương thông thường trước khi trừ vào HP; sát thương môi trường trực tiếp (bóng tối, nhiễm độc, hơi nước, Liquid Pain) bỏ qua giáp và i-frames.
- **Di chuyển & Ngắm 8 hướng**: Hỗ trợ đầy đủ 8 hướng (ngang, dọc, chéo) bằng `WASD` hoặc phím mũi tên cho cả di chuyển, vung cận chiến lẫn bắn súng.
- **Lướt (Dash — `Q`)**: Cho phép **đi xuyên kẻ địch** và nhận **360 ms bất tử (i-frames)**; sau khi dính đòn thường nhận **500 ms i-frames**.

### Kho vũ khí
- **Cận chiến**: `Bat` (Gậy bóng chày) — đánh hình cung theo hướng ngắm 8 hướng.
- **Súng**: `Pistol` (khởi đầu), `Shotgun` (rơi từ Boss 1), `AK-47` (rơi từ Boss 2) — có băng đạn, nạp đạn (`R`) và âm thanh riêng biệt.
- **Hỗ trợ chiến thuật**: `Almond Water` (`F`) — tạo vùng an toàn (Safe Zone), đẩy lùi/làm choáng Boss 4 (có cơ chế giảm dần thời gian choáng và miễn choáng tạm thời để cân bằng).

### Vật phẩm tiêu hao & Lục soát thùng chứa
Khi tương tác (`E`) với thùng/tủ có thể mở, vật thể sẽ đổi sang trạng thái đã mở và rơi vật phẩm theo bảng xác suất:
- **20%** (khi còn hồ sơ chưa đọc): Hồ sơ tài liệu lore (`NotePickup`, không trùng lặp).
- **Còn lại**: Đạn tương ứng theo tầng (50%), **Bandage** `+25 HP` (22%), **Kevlar Armor** `+25 Armor` (16%), **Almond Water** (6%), **Liquid Pain** (6% — trừ `15 HP` đổi lấy buff **giảm 30% sát thương nhận trong 60 giây**), cùng **Antidote** giải nhiễm độc ở Tầng 2.

---

## Điều khiển

| Phím | Chức năng |
| :--- | :--- |
| `W` `A` `S` `D` hoặc `↑` `↓` `←` `→` | Di chuyển & ngắm 8 hướng |
| `SPACE` | Tấn công (bắn súng / vung cận chiến) |
| `Q` | Lướt (Dash) xuyên kẻ địch kèm i-frames |
| `E` | Tương tác / Nhặt vật phẩm / Lục soát tủ đồ |
| `1` / `2` / `3` | Chuyển nhanh các ô vũ khí |
| `R` | Nạp đạn (Reload) |
| `F` | Sử dụng Almond Water |
| `SPACE` / `E` (nhấn liên tục) | Vùng vẫy thoát khỏi đòn Wall Snatch của Boss 4 |
| `ESC` | Đóng bảng đọc tài liệu / ghi chú |
| `M` | Bật / Tắt âm thanh (Mute) |
| `F11` hoặc `Alt + Enter` | Chuyển đổi chế độ Toàn màn hình (Fullscreen) |

---

## Kiến trúc & Cấu trúc thư mục

Dự án được tổ chức rõ ràng theo mô hình phân tách **Model – Rendering – Map – Audio**, kết hợp cấu hình **data-driven** qua các tệp `.properties`:

```text
OOP/
├── src/
│   ├── game/                  # Điểm khởi chạy (MainGame - JFrame 1024x576, Fullscreen)
│   ├── audio/                 # SoundService, AudioConfig, AudioPlayer, SoundId (49 hiệu ứng & nhạc nền)
│   ├── map/                   # MapGenerator, FloorTheme, Room, RoomTemplate, RoomNode, TileType
│   ├── model/
│   │   ├── combatant/         # Entity, Player, Enemy (AI tránh vật cản ±45°/±90°), Creep, Boss1/Boss2/Boss4
│   │   ├── floor/             # Cơ chế đặc thù theo tầng (darkness, pipedream, experiment)
│   │   ├── note/              # EnemyNote — hệ thống hồ sơ lore tải từ properties
│   │   ├── pickup/            # Đạn, hồi máu, giáp, chìa khóa tầng, vũ khí rơi, LiquidPain, Antidote
│   │   ├── prop/              # RoomProp — vật thể tĩnh & thùng chứa tương tác
│   │   └── weapon/            # Weapon, Firearm (Pistol, Shotgun, AK47), MeleeWeapon (Bat), AlmondWater
│   ├── screens/
│   │   ├── assets/            # AssetLoader, AnimationCatalog (nạp GIF / sprite sheet / sequence)
│   │   ├── effects/           # CombatTelegraph, AcidTrail, SmilerRenderer, hiệu ứng hình ảnh
│   │   ├── gameplay/          # GamePanel, vòng lặp game (update / render)
│   │   ├── input/             # KeyHandler
│   │   ├── lighting/          # LightSystem (ánh sáng động, đèn hành lang, bóng tối)
│   │   ├── panels/            # IntroPanel, GameOverPanel, GameWinPanel
│   │   └── render/            # RoomRenderer, HudRenderer, FloorEffectRenderer, EntityRenderer
│   └── test/                  # Test — kiểm thử cấu hình & tài nguyên âm thanh
│
└── assets/
    ├── audio/                 # Tệp âm thanh (.wav)
    ├── config/                # animations.properties, audio.properties, enemy_notes.properties
    ├── entities/              # player/, bosses/ (boss1, boss2, boss4), creeps/
    ├── floors/                # floor1/, floor2/, floor3/ (tiles, props, specimens, raw)
    ├── pickups/               # ammo/, consumables/, keys/, misc/, weapons/
    ├── ui/                    # hud/ (armor, heart, bullet), screens/ (intro, win, game over)
    └── vfx/                   # overlays/
```

### Điểm nổi bật về thiết kế OOP
- **Kế thừa & Đa hình**: Hệ thống phân cấp rõ ràng `Combatant` → `Player` / `Enemy` → `Creep` / `Boss`; `Weapon` → `Firearm` / `MeleeWeapon`; `Pickup` cho từng loại vật phẩm.
- **Data-Driven Configuration**: Toàn bộ animation (`assets/config/animations.properties`), âm thanh (`assets/config/audio.properties`) và tài liệu lore (`assets/config/enemy_notes.properties`) đều được nạp động, dễ dàng mở rộng mà không cần sửa logic lõi.
- **Tách biệt Logic & Hiển thị**: Lớp `model` độc lập với hệ thống vẽ trong `screens/render`, hỗ trợ ánh sáng động (`LightSystem`), cảnh báo chiêu thức (`CombatTelegraph`) và cache sprite tối ưu hiệu năng.

---

## Hướng dẫn cài đặt & Chạy game

### Yêu cầu hệ thống
- **JDK 17 trở lên** (khuyến nghị JDK 17 hoặc JDK 21).
- Không cần cài đặt Maven, Gradle hay thư viện ngoài.

### Cài đặt bằng dòng lệnh (CLI)

**Windows (PowerShell):**
```powershell
New-Item -ItemType Directory -Force -Path out\production | Out-Null
$sources = Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -d out\production $sources
java -cp "out\production;assets" game.MainGame
```

**macOS / Linux (Bash):**
```bash
mkdir -p out/production
javac -encoding UTF-8 -d out/production $(find src -name "*.java")
java -cp "out/production:assets" game.MainGame
```


## Đội ngũ phát triển

| Thành viên | Vai trò chính |
| :--- | :--- |
| **Vũ Đình An** | Map Developer, Engine & Rendering Architecture |
| **Nguyễn Quốc Anh** | Combat Developer, Gameplay Systems & Prop Interactions |
| **Nguyễn Đức Trung** | Creep Developer, QA tester & Audio System |
| **Hoàng Anh** | Creep Developer & QA tester |
| **Bảo** | Creep Developer & QA tester |
