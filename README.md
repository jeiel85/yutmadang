<img src="docs/icon.webp" width="112" align="right" alt="윷마당 아이콘">

# 윷마당 — 윷놀이 건설 게임

윷을 던져 말을 몰고, 윷판 위에 집을 지어 마당마다 커지는 목표를 채우는 게임입니다. 도, 개, 걸, 윷, 모는 그대로인데 윷판이 판마다 달라집니다.

**[소개 페이지](https://jeiel85.github.io/yutmadang/)** · [Play 비공개 테스트 참여](https://play.google.com/apps/testing/com.jeiel85.yutmadang)([테스터 그룹](https://groups.google.com/g/sitdory-tester) 가입 후) · [개인정보처리방침](https://jeiel85.github.io/yutmadang/privacy.html)

| 영어 이름 | 장르 | 기기 | 기술 | 상태 |
|---|---|---|---|---|
| Yut Madang | 윷놀이 건설 게임 | Android 8.0 이상 | Kotlin · libGDX | Google Play 비공개 테스트 |

- 패키지: `com.jeiel85.yutmadang` (디버그는 `.debug`). Google Play 비공개 테스트에 올립니다([docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md)). GitHub에는 소스만 있고 APK는 내지 않습니다.
- 0.2.1까지는 컴퓨터와 번갈아 두는 보통 윷놀이였습니다. 0.3.0에서 규칙·그림·소리·엔진을 모두 새로 만들었습니다([docs/DECISIONS.md](docs/DECISIONS.md)).

![화면](docs/screens.jpg)

## 놀이

- **던지기**: 꾹 누르고 있다가 힘 막대가 금빛일 때 놓으면 좋은 윷이 더 자주 나옵니다. 너무 세면 멍석 밖으로 나갈 수 있습니다(낙). 윷과 모는 한 번 더 던집니다. 앞의 셋이 같은 면이면 마지막 하나가 끝까지 흔들립니다.
- **옮기기**: 던진 윷 가운데 하나를 고르고 갈 곳을 누릅니다. 갈 곳마다 얼마를 벌지 적혀 있습니다. 모서리와 가운데에 딱 선 말은 지름길로 갈 수 있습니다.
- **벌기**: 빈 칸은 1냥, 집은 집마다 다르게 줍니다. 잇달아 벌수록 조금씩 더 법니다.
- **업기**: 같은 칸의 말은 함께 가고 함께 법니다. 여럿이 한꺼번에 돌아오면 큰돈과 **복**이 들어오고, 복은 그 판이 끝날 때까지 모든 벌이를 늘립니다.
- **도깨비**: 딱 그 자리에 서면 잡고 한 번 더 던집니다. 도깨비가 밟으면 말이 처음으로 쫓겨납니다.
- **마당**: 윷이 떨어지기 전에 목표를 채우면 집을 하나 짓습니다(14가지, 여섯은 멀리 갈수록 알게 됩니다). 같은 집 위에 지으면 층이 올라갑니다(3층까지).
- **별난 마당**: 넷째 마당부터 장날, 보름달, 도깨비 소동이 섞여 옵니다. 다음 마당이 무엇인지는 집을 지을 때 보입니다.
- 지면 광고를 보고(광고를 없앤 사람은 바로) 한 번 윷을 세 번 더 던질 수 있습니다.
- **장터**에서 엽전으로 물건 5종을 올리고 윷가락 6종을 삽니다.
- **과제** 30개가 셋씩 걸립니다. 놀던 중에 끝내면 바로 보상을 받고, 새 과제는 그 판이 끝난 뒤에 옵니다.

## 구조

규칙과 화면을 나눈 두 층입니다. 화면은 규칙(`Run`)이 내놓는 사건(`Event`)을 줄 세워 하나씩 그림·소리·진동으로 보여 줍니다. 규칙은 화면 없이 시험하고, 봇이 화면 없이 수백 판을 둘 수 있습니다. 안드로이드에 관한 것은 `Host`·`Trade` 인터페이스 너머에 있어, 같은 게임이 PC 창에서도 그대로 돌고 그 창에서 화면을 찍습니다.

| 모듈 / 꾸러미 | 책임 |
| --- | --- |
| `game` `core/Rules.kt` | 균형을 정하는 숫자, 윷과 집의 목록, 윷판의 길과 자리 |
| `game` `core/Run.kt` | 한 판: 던지기, 옮기기, 집마다의 벌이, 도깨비, 마당과 짓기 |
| `game` `core/Save.kt`, `Breaks.kt` | 판 뒤에 남는 것(기록·엽전·물건·윷가락) / 전면 광고 간격 |
| `game` `core/Goals.kt` | 과제 목록과 세는 법, 놀이를 지켜보며 세기(`Watch`) |
| `game` `core/Bots.kt` | 솜씨가 다른 손 셋으로 균형 재기 |
| `game` `view/Game.kt` | 어느 화면이 떠 있는지와 그 단추들, 짓기, 저장 |
| `game` `view/Yard.kt`, `Bits.kt` | 윷판의 모습과 손맛(윷 날리기, 뛰는 말, 멈춤·흔들림), 먼지와 엽전과 글자 |
| `game` `view/Tasks.kt` | 과제 줄과, 끝냈을 때 내려오는 알림 |
| `game` `view/Ui.kt`, `Kit.kt`, `Ears.kt`, `Words.kt` | 단추와 판 / 그림·글자·도형 / 소리와 음악 / 이름과 설명 |
| `app` | 안드로이드 껍데기, 광고(`shop/Ads.kt`)와 결제(`shop/Shop.kt`) |
| `desktop` | PC 창, 스스로 두는 모습과 모든 화면을 찍는 도구 |

저장(`village` SharedPreferences)은 `save`(`2;최고 점수;가장 멀리 간 마당;한 횟수;엽전;물건…;윷가락…;쓰는 윷가락`), `run`(하던 판), `goals`(`1;끝냈는지…;걸린 셋;얼마나 했는지`), `sound`, `music`, `feel`입니다. 광고를 없앴는지는 전부터 쓰던 `play`의 `noads`에 그대로 있습니다. 0.2.1까지의 승패와 두던 판은 규칙이 달라 이어 쓰지 않습니다.

## 만들고 확인하기

```powershell
.\gradlew.bat :game:test                       # 규칙과 저장, 솜씨 순서(아무거나 < 눈앞의 돈 < 한 수 앞)
.\gradlew.bat :desktop:play                    # PC 창에서 해 보기
.\gradlew.bat :app:assembleDebug
```

- `tools/film.sh <seed> <부터> <까지> <간격> [몇째 마당]`, `tools/film.sh pages`: 창 없이 찍어 `build/film/sheet.jpg`로 모읍니다. 먼저 `:desktop:path`를 빌드합니다.
- `.\gradlew.bat :desktop:play --args="monkey <seed> <분>"`: 창 없이 아무 단추나 누르고 아무 데나 끌며 그만큼 논 뒤, 멈추거나 없는 소리를 찾거나 누를 것이 없어지면 마지막에 한 일과 함께 오류로 끝납니다.
- `tools/play.py`: 에뮬레이터에서 처음부터 끝까지 눌러 봅니다. GitHub Actions `check`가 디버그판과 배포판을 나눠 돌립니다.
- 그림: `art/STYLE.md`가 기준이고 `art/new/`가 원본입니다(이미지 생성 도구로 그림). `tools/art.py`가 오려 `assets/gfx`에 넣습니다. 단추의 나무판과 제목은 `tools/wood.py`가 깎습니다(나이테, 칼자국, 닳은 칠을 셈으로 만듭니다).
- 소리: `tools/sound.py`가 전부 합성합니다(장구, 북, 꽹과리, 징, 가야금, 대금, 윷가락. 녹음이나 외부 음원 없음).
- 글꼴: Black Han Sans, Pretendard의 일부(SIL OFL 1.1, `assets/fonts/OFL-*.txt`).

광고는 Google의 시험용 ID라 수익이 없고, `remove_ads` 상품은 아직 등록하지 않았습니다. 진짜로 켜기 전에 할 일은 [BACKLOG.md](BACKLOG.md)에 있습니다.
