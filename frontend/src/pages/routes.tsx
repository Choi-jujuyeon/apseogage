/**
 * 화면 라우트 (요구사항 정의서 6장 SCR-01 ~ SCR-16).
 * Phase 1 은 stub 이다. 실제 화면은 이후 Phase 에서 구현한다.
 */

export interface ScreenRoute {
  id: string
  path: string
  title: string
}

export const SCREEN_ROUTES: ScreenRoute[] = [
  { id: 'SCR-01', path: '/login', title: '로그인·회원가입·사업장 설정' },
  { id: 'SCR-02', path: '/connections', title: '데이터 연결 센터' },
  { id: 'SCR-03', path: '/connections/sync', title: '동기화 진행' },
  { id: 'SCR-04', path: '/detections', title: '자동 탐지 확인' },
  { id: 'SCR-05', path: '/dashboard', title: 'Financial Twin Dashboard' },
  { id: 'UI-DIAG', path: '/diagnosis', title: '내 가게 진단 · 연결 전' },
  { id: 'UI-CHAT', path: '/ai/chat', title: 'AI에게 물어보기 · 연결 전' },
  { id: 'SCR-06', path: '/scenarios/editor', title: '시나리오 편집기' },
  { id: 'SCR-07', path: '/scenarios/editor/questions', title: 'AI 확인 질문' },
  { id: 'SCR-08', path: '/scenarios/editor/review', title: '구조화 결과 확인' },
  { id: 'SCR-09', path: '/scenarios/search', title: '탐색 진행' },
  { id: 'SCR-10', path: '/scenarios/rescue-plans', title: 'Rescue Plan 비교' },
  { id: 'SCR-11', path: '/scenarios/result', title: '시뮬레이션 결과' },
  { id: 'SCR-12', path: '/scenarios/result/detail', title: '결과 상세' },
  { id: 'SCR-13', path: '/scenarios/saved', title: '저장된 미래' },
  { id: 'SCR-14', path: '/alerts', title: '알림 센터' },
  { id: 'SCR-15', path: '/alerts/:alertId', title: '이상 변화 상세' },
  { id: 'SCR-16', path: '/me', title: '마이페이지' },
]
