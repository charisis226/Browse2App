# Google Play 등록 준비사항

Browse2App을 Google Play에 등록하기 위한 준비 현황과 할 일을 관리하는 문서입니다.
작업이 끝날 때마다 체크박스(`[x]`)와 "진행 기록"을 갱신하세요.

- 앱 ID: `com.phytoncider.browse2app`
- 계정 유형: **개인 계정**
- 최종 갱신: 2026-11-29
- 표기: ✅ 완료 / 🔧 진행 중 / ⬜ 할 일 / 👤 사용자가 직접 해야 함

> 정책·요건은 자주 바뀝니다. 아래 내용은 작성 시점(2026-11)에 확인한 기준이며,
> 제출 직전에 각 공식 문서 링크에서 다시 확인하세요.

---

## 0. 전체 일정 (개인 계정 기준)

| 단계 | 내용 | 대략 기간 |
|---|---|---|
| 1 | 개발자 계정 가입·결제·본인 확인 | 수일 |
| 2 | 앱 파일(AAB)·스토어 정보·정책 설문 준비 | 수일 |
| 3 | 내부 테스트로 설치 확인 | 당일 |
| 4 | **비공개 테스트: 테스터 12명 이상, 14일 연속 유지** | **최소 14일** |
| 5 | 프로덕션 액세스 신청 → 심사 | 수일 |
| 6 | 정식 출시 | - |

---

## 1. 개발자 계정 👤

- [ ] Play Console 가입, 등록비 **25달러(1회)** 결제 — <https://play.google.com/console/signup>
- [ ] 본인 신원 확인(신분증·연락처·주소 증빙) 완료
- [ ] 개발자 이름·연락처 이메일 확정 (스토어에 공개되는 정보)

**개인 계정 필수 요건 (2023-11-13 이후 생성된 계정)**
- 프로덕션 출시 전에 **비공개 테스트(closed test)에 테스터 12명 이상이 14일 연속으로 옵트인**해 있어야 합니다.
  프로덕션 액세스를 신청하는 날에도 12명이 유지되어야 합니다.
- 공개(open) 테스트는 이 요건에 포함되지 않습니다.
- 공식 안내: <https://support.google.com/googleplay/android-developer/answer/14151465>

**테스터 모집**
- [ ] 테스터 12명 이상 확보 (Gmail 계정 필요, 지인·커뮤니티 등)
- [ ] 비공개 테스트 트랙에서 테스터 이메일 목록 또는 Google 그룹 등록
- [ ] 테스트 시작일 기록: ____ (14일 뒤: ____)

---

## 2. 앱 파일 (AAB)

| 항목 | 상태 | 비고 |
|---|---|---|
| AAB 빌드 | ✅ | Actions가 `Browse2App.aab`를 빌드해 Release에 첨부 |
| 서명 | ✅ | 고정 키로 서명 (아래 3번 참고) |
| `targetSdk` 36 | ✅ | 신규 앱·업데이트는 2026-08-31부터 Android 16(API 36) 필수 |
| `compileSdk` 36 / AGP 8.10.1 / Gradle 8.11.1 | ✅ | API 36 빌드를 위해 상향 |
| 가장자리 UI(edge-to-edge) 대응 | ✅ | `EdgeInsets` 로 시스템 바 영역 여백 처리. 실기기 확인 필요 ⬜ |
| 버전 자동 증가 | ✅ | `versionCode` = 빌드 번호, `versionName` = `1.3.<빌드번호>` |
| 64비트 | ✅ | 네이티브 코드 없음 |

- 대상 API 요건 공식 안내: <https://support.google.com/googleplay/android-developer/answer/11926878>
- AAB 받는 곳: GitHub Release의 `Browse2App.aab`
  (예: `https://github.com/charisis226/Browse2App/releases/latest/download/Browse2App.aab`)

---

## 3. 앱 서명 (되돌릴 수 없는 결정 ⚠️)

Play는 **Play 앱 서명**을 사용합니다. 처음 앱을 만들 때 어떤 키를 쓸지 선택합니다.

| 선택지 | 장점 | 단점 |
|---|---|---|
| **A. 기존 키를 앱 서명 키로 올리기 (선택함)** | GitHub에서 받아 설치한 기존 사용자가 Play 버전으로 **덮어 설치 가능** | 키 내보내기(PEPK) 작업이 필요 |
| B. Google이 새 키 생성 | 간단 | 기존 APK 설치본과 서명이 달라 **덮어 설치 불가**(삭제 후 재설치, 저장 데이터 손실) |

- [x] 선택: **A (기존 키 업로드)** — 앱 생성 후에는 변경할 수 없음
- 서명 키 백업 위치(저장소 밖): `D:\Projects\Browse2App-signing\` (`browse2app.jks`, `credentials.txt`)
  - [ ] 다른 안전한 곳에도 백업 👤 (키 분실 시 업데이트 불가)
- 키와 비밀번호는 저장소에 올리지 않습니다. CI에는 GitHub Secrets로만 전달합니다.
- 키 유효기간: 약 27년(2053년까지). Play 요건(2033-10-22 이후까지 유효)을 충족합니다.

### 3-1. 기존 키를 앱 서명 키로 올리는 절차

> Play Console 화면 문구는 바뀔 수 있으니 이름이 조금 달라도 같은 항목을 찾으세요.

**준비**
- 키 파일: `D:\Projects\Browse2App-signing\browse2app.jks`
- 별칭(alias): `browse2app`
- 비밀번호: 같은 폴더의 `credentials.txt` (키 비밀번호와 저장소 비밀번호가 같음)
- 자바: Android Studio 에 포함된 `C:\Program Files\Android\Android Studio\jbr\bin\java.exe`

**절차**
1. Play Console에서 **앱 만들기**를 완료합니다. (이름, 한국어, 앱, 무료, 선언 체크)
2. 왼쪽 메뉴 **테스트 → 내부 테스트 → 새 버전 만들기**를 엽니다.
   (프로덕션이나 비공개 테스트에서 만들어도 되지만, 먼저 내부 테스트로 설치를 확인하는 것을 권장)
3. 버전 화면의 **앱 무결성/앱 서명** 영역에서 **서명 키 선택**을 누르고,
   **"Java 키 저장소에서 키를 내보내 업로드"** 에 해당하는 옵션(기존 키 사용)을 고릅니다.
4. 같은 화면에서 두 가지를 내려받아 `D:\Projects\Browse2App-signing\` 에 저장합니다.
   - **PEPK 도구** (`pepk.jar`)
   - **암호화 공개 키** (`encryption_public_key.pem`)
5. PowerShell에서 아래 명령을 실행합니다. 실행하면 키 저장소 비밀번호와 키 비밀번호를 물어보니
   `credentials.txt` 의 값을 붙여 넣습니다. (비밀번호를 명령어에 직접 쓰지 마세요)

   ```powershell
   Set-Location D:\Projects\Browse2App-signing
   & "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" -jar pepk.jar --keystore=browse2app.jks --alias=browse2app --output=play_signing_key.zip --include-cert --rsa-aes-encryption --encryption-key-path=encryption_public_key.pem
   ```
6. 만들어진 `play_signing_key.zip` 을 Play Console의 해당 화면에 **업로드**합니다.
   (이 zip은 Google 공개 키로 암호화돼 있어 Google만 풀 수 있습니다. 그래도 사용 후에는 삭제하세요.)
7. **업로드 키**를 묻는 화면이 나오면 간단하게 **같은 키를 업로드 키로 사용**을 선택합니다.
   - 대안: 새 업로드 키를 따로 만들면 키 유출 때 더 안전하지만, CI의 Secrets를 바꾸고
     GitHub APK용 서명 키와 Play용 AAB 서명 키를 따로 관리해야 해서 번거롭습니다.
8. `Browse2App.aab` (GitHub Release에서 받은 것)를 업로드합니다.
   - AAB 는 위에서 정한 업로드 키(= 같은 키)로 서명돼 있어야 합니다. CI가 이미 이 키로 서명합니다.
9. 업로드가 통과하면 **앱 서명** 메뉴에서 앱 서명 인증서 지문(SHA-256)을 확인합니다.
   아래 값과 같으면 성공입니다.

   ```
   96:C2:5E:8E:90:8D:99:AD:0C:FD:0F:10:18:92:0F:8B:21:2F:E5:9F:AB:A5:6D:AA:18:01:7E:CC:52:1F:F1:06
   ```
   (APK 로 확인하려면 `apksigner verify --print-certs Browse2App.apk` 출력의 `certificate SHA-256 digest` 값과 비교)

**주의**
- 이 선택은 **앱당 한 번만** 할 수 있고, 이후에는 앱 서명 키를 마음대로 바꿀 수 없습니다.
- 키 파일과 비밀번호를 잃어버리면 업로드 키는 Google에 요청해 재설정할 수 있지만,
  앱 서명 키 자체는 Google이 보관하게 되므로 그 점은 안전합니다. (그래도 백업은 필수)
- 기존 APK 사용자는 서명이 같아지므로, Play 버전(또는 같은 키로 서명한 GitHub APK)을 그대로 덮어 설치할 수 있습니다.
  단, Play 버전과 GitHub 버전은 `versionCode`가 서로 어긋나지 않게(항상 더 큰 번호로) 올려야 합니다.
  (지금은 빌드 번호가 자동 증가하므로 문제 없음)

---

## 4. 스토어 등록 정보

초안: [play-store-listing-ko.md](play-store-listing-ko.md)

- [ ] 앱 이름 (30자 이내)
- [ ] 짧은 설명 (80자 이내)
- [ ] 자세한 설명 (4000자 이내)
- [x] 앱 아이콘 **512×512 PNG** — [`play-store/icon-512.png`](play-store/icon-512.png)
- [x] 소개 이미지(feature graphic) **1024×500** — [`play-store/feature-graphic-1024x500.png`](play-store/feature-graphic-1024x500.png)
- [ ] 폰 스크린샷 **2장 이상** (권장 4~8장, 가로/세로 비율 16:9~9:16)
- [ ] 앱 카테고리: 도구(Tools)
- [ ] 연락처 이메일, (선택) 웹사이트
- [x] 적응형(Adaptive) 런처 아이콘 적용 (Android 13 테마 아이콘용 단색 레이어 포함, API 24~25는 대체 벡터)

---

## 5. 정책·설문

### 5-1. 개인정보처리방침 (필수)
- [x] 문서 작성: [privacy-policy.md](privacy-policy.md)
- [ ] 공개 URL 확정 후 Play Console에 입력.
  GitHub에서 바로 열리는 주소: `https://github.com/charisis226/Browse2App/blob/main/docs/privacy-policy.md`
  (원하면 GitHub Pages로 별도 주소를 만들 수 있음)
- [x] 문서의 **연락처 이메일**을 실제 주소(charisis226@gmail.com)로 교체

### 5-2. 데이터 보안(Data safety) 설문 — 답변 초안
- 앱이 **개발자 서버로 수집·전송하는 데이터: 없음**
- 앱 내 저장: 사용자가 입력한 사이트 목록(기기 내부 저장, 외부 전송 없음)
- 앱 잠금: 기기의 생체/화면 잠금 사용, 생체 정보는 앱이 접근하지 않음
- 사용자가 등록한 사이트는 WebView로 열리며, 해당 사이트의 데이터 처리는 그 사이트 운영자의 몫
- 결론: "데이터를 수집하지 않음 / 공유하지 않음"으로 신고 (제출 시 최종 확인)

### 5-3. 기타 설문
- [ ] 콘텐츠 등급 설문 (사용자 생성 콘텐츠 없음, 폭력·성적 내용 없음 → 낮은 등급 예상)
- [ ] 타깃 연령: 18세 이상 또는 일반(아동 대상 아님)
- [ ] 광고 포함 여부: **아니요**
- [ ] 뉴스 앱 / 정부 앱 / 금융 기능 여부: 아니요
- [ ] 권한 선언 확인: `INTERNET`, `WRITE_EXTERNAL_STORAGE`(Android 9 이하 다운로드용, `maxSdkVersion=28`), 생체 인증

---

## 6. 심사 위험 요소와 대응

| 위험 | 상태 | 대응 |
|---|---|---|
| WebView의 SSL 오류 무시(`proceed()`) 코드는 Play 보안 검사에서 차단될 수 있음 | ✅ 대응 | 「인증서 오류 무시」 옵션 제거. 대신 **사용자가 지문을 확인해 등록한 인증서에 한해** 통과 (아래 참고) |
| 웹사이트 래퍼 앱은 "최소 기능" 정책에 걸릴 수 있음 | ⬜ | 스토어 설명에 사이트 관리·전환·순서 편집·앱 잠금·전체화면 등 고유 기능을 분명히 기재 |
| HTTP(평문) 허용 | ⬜ | 설명에 사내망·로컬 서버용이라는 목적 명시 |
| 외부 앱 실행(intent) | ✅ | `mailto/tel/sms/geo`만 허용, `intent:` 등은 차단 |
| 가져오기 파일 변조 | ✅ | 가져올 때 신뢰 인증서 정보는 항상 비우고, 이상한 호스트는 거름 |

**인증서 지문 등록 방식 (구현 내용)**
- 자체 서명 인증서 서버에 접속하면 연결을 막고, **인증서 지문(SHA-256)·발급 대상·오류 사유**를 보여 줍니다.
- 사용자가 서버 관리자에게 받은 지문과 대조한 뒤 「신뢰하고 접속」을 누르면, **그 인증서의 지문만** 해당 사이트에 저장합니다.
- 이후에는 저장된 지문과 **정확히 일치하는 인증서일 때만** 통과합니다. 인증서가 바뀌면 다시 확인을 거칩니다.
- 설정 화면에서 「신뢰 해제」로 언제든 지울 수 있습니다.
- ⚠️ 코드에 `proceed()` 호출이 남아 있어 **정적 검사에서 경고가 날 가능성은 완전히 없지 않습니다.**
  경고가 나면 Play용 빌드에서 이 기능을 빼는 방안(빌드 변형)으로 전환합니다. (제출 결과에 따라 판단)

---

## 7. 출시 절차 체크리스트

1. [ ] Play Console에서 **앱 만들기** (이름, 기본 언어 한국어, 앱/무료)
2. [ ] 앱 서명 방식 선택 (3번)
3. [ ] **내부 테스트** 트랙에 `Browse2App.aab` 업로드 → 본인 폰에서 설치·동작 확인
4. [ ] 스토어 등록 정보·정책 설문 입력 (4, 5번)
5. [ ] **비공개 테스트** 트랙 생성, 테스터 12명 등록, AAB 업로드, 14일 유지
6. [ ] 테스트 기간 중 피드백 반영 (새 버전은 Release의 새 AAB로 교체 업로드)
7. [ ] 프로덕션 액세스 신청 (테스트 운영 방식·피드백 반영 내용을 작성)
8. [ ] 프로덕션 트랙에 출시 → 심사
9. [ ] 승인 후 점진적 출시(예: 20% → 100%)

---

## 8. 업데이트 방법 (출시 이후)

1. 코드를 `main`에 푸시하면 Actions가 서명된 APK·AAB를 빌드해 Release에 올립니다.
2. Release의 `Browse2App.aab`를 내려받아 Play Console에서 새 버전으로 업로드합니다.
   - `versionCode`는 빌드 번호라 자동으로 증가하므로 중복되지 않습니다.
3. 출시 노트(변경 사항)를 작성하고 검토 후 게시합니다.

---

## 9. 진행 기록

| 날짜 | 내용 |
|---|---|
| 2026-11-29 | 적응형 런처 아이콘, 512 아이콘, 소개 이미지(1024×500) 제작. 앱 UI 다듬기(서랍 문구·이름/주소 크기, 삭제 확인, 메뉴 아이콘) |
| 2026-11-29 | 준비 문서 작성. AAB 빌드, targetSdk 36 상향, 인증서 지문 등록 방식 적용, 개인정보처리방침·스토어 설명 초안 작성 |

## 참고 링크
- 개인 계정 테스트 요건: <https://support.google.com/googleplay/android-developer/answer/14151465>
- 대상 API 수준 요건: <https://support.google.com/googleplay/android-developer/answer/11926878>
- 대상 API 수준(개발자 문서): <https://developer.android.com/google/play/requirements/target-sdk>
