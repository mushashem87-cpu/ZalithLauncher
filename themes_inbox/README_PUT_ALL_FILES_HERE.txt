Put ALL downloaded theme files (.mp4, .webm, .gif, .webp, .png, .jpg) into this ONE folder!
When GitHub Actions builds the APK, run:
    python3 sort_themes.py --compress

Every file is automatically sorted into the APK before Gradle compiles:
  Main BG   -> ZalithLauncher/src/main/res/raw/cloud_wall_{1..8}.mp4
  Card slot -> ZalithLauncher/src/main/assets/themes/t{1..8}/{sidebar|welcome|version|account|picture}.{ext}

Character keywords (1..8):
  1. Sung Jin-Woo  : jinwoo, jin-woo, solo, beru, monarch
  2. Ryomen Sukuna : sukuna, ryomen, jogo, curses
  3. Gojo Satoru   : gojo, satoru, hollow, infinity, jjk
  4. Killua Zoldyck: killua, zoldyck, godspeed, hxh
  5. Raiden Shogun : raiden, shogun, magatsu, eternity, genshin
  6. Makima        : makima, chainsaw
  7. 2B            : 2b, nier, yorha, blindfold, kitsune
  8. Boa Hancock   : boa, hancock, one-piece, stampede

Optional slot keywords in filename:
  main / bg / wall, sidebar / side, welcome / java, version / ver / play, account / acc, picture / pic
(If no slot keyword is included, files automatically fill the next empty slot for that character!)
