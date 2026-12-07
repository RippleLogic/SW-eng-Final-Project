package game;

/* 전용 이미지를 쓰는 보스 */
interface BossArt
{
    String imageFile();     // assets/monsters 안의 파일 이름

    int figureHeight();     // 화면에서 그릴 키 (좌표 단위)
}
