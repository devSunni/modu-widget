# Modu Widget (Android)

플러그인 구조로 확장할 수 있는 모던 Android 홈 화면 위젯(Jetpack Glance) 프로젝트입니다.  
첫 번째 기본 플러그인으로 **카카오모빌리티 자동차 길찾기 API** 기반 `집 ↔ 회사` 실시간 소요시간 위젯이 포함되어 있습니다.

## GitHub Actions 자동 빌드 & Releases 바로 설치 방법

1. GitHub에서 새 저장소(`modu-widget`)를 생성하고 이 프로젝트 파일들을 `main` 브랜치에 push합니다.
2. 저장소 상단 **Actions** 탭에서 `Build & Release Android APK` 워크플로가 자동 실행됩니다(약 2~3분 소요).
3. 빌드가 완료되면 저장소 우측(또는 모바일 상단) **Releases** 페이지에 `Modu Widget Latest` 릴리즈가 자동 생성됩니다.
4. 스마트폰에서 **ModuWidget-latest.apk**를 바로 탭해 다운로드하고 설치합니다(압축 해제 불필요, 알 수 없는 앱 설치 허용 필요).
5. **Modu Widget** 앱을 열어 **Kakao REST API 키**와 **집/회사 위도·경도**를 입력하고 저장한 뒤, 홈 화면에서 위젯을 추가합니다.

> 코드를 수정해 `main` 브랜치에 다시 push하면 `latest` 릴리즈의 APK가 최신 빌드로 자동 교체되며, `v1.0.0` 같은 태그를 push하면 별도의 버전별 릴리즈가 생성됩니다.

## 새 플러그인 추가 방법

1. `app/src/main/java/com/modu/widget/plugin/` 아래에 `WidgetPlugin` 인터페이스를 구현한 새 클래스를 만듭니다.
2. `PluginRegistry.kt`의 `allPlugins` 리스트에 1줄 추가합니다.
3. GitHub에 push하면 Releases 페이지에 새 APK가 자동 배포됩니다.
