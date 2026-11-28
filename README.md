# Browse2App

접속할 **URL/IP · 포트 · 추가 주소(/remote 등)** 만 설정하면 해당 웹페이지를 앱처럼 열어주는 안드로이드 WebView 앱입니다.

## 사용법
1. 앱 첫 실행 시 설정 화면이 열립니다.
2. 프로토콜(http/https), 호스트(IP 또는 도메인), 포트, 추가 주소를 입력합니다.
   - 호스트 칸에 `http://192.168.0.10:8080/remote` 처럼 전체 주소를 붙여 넣어도 자동 분해됩니다.
3. `저장하고 접속`을 누르면 접속합니다. 이후 설정은 우상단 ⋮ 메뉴 → `설정`에서 변경합니다.

## 기능
- **프로필**: 접속 주소를 여러 개 저장(설정 화면의 프로필 선택 → `+ 새 프로필 추가`), ⋮ 메뉴 → `프로필 전환`으로 즉시 변경
- **전체화면**: 상태바·툴바를 숨기고 우상단 반투명 ⋮ 버튼으로 메뉴 사용 (설정 → 공통 설정)
- **앱 잠금**: 지문/얼굴/화면 잠금으로 실행 시 인증, 백그라운드 30초 초과 후 복귀 시 재인증. 켜면 최근 앱 화면 미리보기와 스크린샷이 막힙니다.
- http(평문) 접속 허용, 프로필별 자체 서명 HTTPS 인증서 오류 무시 옵션
- 당겨서 새로고침, 뒤로가기 = 웹 히스토리 뒤로, 접속 실패 시 재시도/설정 화면
- 파일 업로드, 파일 다운로드, 쿠키/로컬스토리지 유지, 화면 켜짐 유지 옵션

## 빌드 방법
### A. Android Studio (가장 쉬움)
`Browse2App` 폴더를 열고 Sync 후 **Build → Build APK(s)**.
결과: `app/build/outputs/apk/debug/app-debug.apk`

### B. 명령줄
JDK 17 + Android SDK(platform 34) 설치 후:
```
./gradlew assembleDebug      # gradlew가 없으면: gradle wrapper && ./gradlew assembleDebug
```

### C. GitHub Actions
이 폴더를 GitHub 저장소로 올리면 `.github/workflows/build.yml`이 APK를 빌드해 Artifacts로 제공합니다.

## 폰에 설치
APK를 폰으로 옮겨 실행하고, "출처를 알 수 없는 앱 설치"를 허용하면 됩니다.

## 참고
- 앱 이름/아이콘/패키지명: `strings.xml`의 `app_name`, `drawable/ic_launcher.xml`, `app/build.gradle`의 `applicationId`.
- 보안상 평문 http는 같은 사설망/VPN 안에서만 쓰는 것을 권장합니다.

## 설치 (가장 쉬운 방법)
폰 브라우저에서 아래 링크를 열어 APK를 받아 설치합니다 ("출처를 알 수 없는 앱 설치" 허용 필요).

https://github.com/charisis226/Browse2App/releases/latest/download/Browse2App.apk

- `main`에 푸시할 때마다 GitHub Actions가 서명된 APK를 빌드해 Release에 올립니다.
- 고정 서명 키를 쓰므로 새 버전을 기존 앱 위에 그대로 덮어 설치할 수 있습니다 (설정 유지).
- 버전은 `1.3.<빌드번호>` 형식으로 자동 증가합니다.

## 사이트 관리
- 자주 가는 주소를 **사이트**로 저장해 두고, 왼쪽 위 ☰ 버튼으로 바로 전환합니다 (브라우저 즐겨찾기를 앱처럼 쓰는 개념).
- ☰ 서랍 맨 아래의 **순서 편집**에서 끌어서 순서를 바꿉니다. 프로토콜은 `HTTPS 사용` 체크박스(기본 HTTP)입니다.
- 앱을 삭제하면 저장한 사이트도 사라지므로, 설정의 **내보내기**로 파일을 만들어 두고 재설치 후 **가져오기**로 복원하세요. (보안상 신뢰한 인증서 정보는 가져올 때 비워지므로 다시 확인·등록해야 합니다.)

## 자체 서명 인증서(HTTPS)
인증서 오류를 통째로 무시하지 않습니다. 자체 서명 서버에 접속하면 인증서 지문(SHA-256)을 보여 주고,
관리자에게 받은 지문과 같을 때 「신뢰하고 접속」을 누르면 **그 인증서만** 해당 사이트에 등록합니다.

## Google Play 등록
준비 현황은 [docs/PLAY_STORE_CHECKLIST.md](docs/PLAY_STORE_CHECKLIST.md) 에서 관리합니다.
