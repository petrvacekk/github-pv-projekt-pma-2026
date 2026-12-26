# AGENTS.md — Ownly | PMA (TUL, 2026/2027)

## 1. Účel a rozsah projektu
Ownly je semestrální Android aplikace pro evidenci osobních věcí, primárně oblečení. Cílem je funkční aplikace střední obtížnosti, jejíž kód student samostatně rozumí a obhájí u zkoušky.

Požadovaný rozsah (převzato z původního AGENTS.md):
- vlastní kategorie a jejich správa;
- evidence oblečení: fotografie, název, popis, pořizovací cena;
- zobrazení, přidání, úprava, mazání, vyhledávání a filtrování položek;
- vytvoření a uložení outfitů z položek šatníku;
- možnost pozdějšího rozšíření na jiné osobní věci.
- Databáze, minimálně CRUD a vlastní originální GitHub Wiki tutoriál pro odevzdání.

Automatický import produktů z URL není součástí základního rozsahu. Cloud, účty, synchronizace, e-shopové API, notifikace apod. nezaváděj bez požadavku studenta.

Repozitář Ownly: https://github.com/petrvacekk/github-pv-projekt-pma-2026
Výuka: https://github.com/zizanek/github-tz-pma-2026/wiki

## 2. Jak se řídit materiály PMA i bez internetu
Tento soubor je samostatný souhrn aplikačních postupů z 37 Wiki stránek vyučujícího (ověřeno 26. 12. 2026), přizpůsobený Ownly. Čísla kapitol níže označují zdrojové výukové materiály. Není nutné klonovat Wiki ani načítat web při každé změně.

- Před úpravou přečti relevantní části tohoto souboru a existující kód. Pokud máš webový přístup a potřebuješ detail, použij odpovídající kapitolu z uvedené Wiki. Pokud přístup nemáš, pracuj podle zde popsaných vzorů; neoznačuj neověřenou informaci za tvrzení vyučujícího.
- Rozlišuj výukové principy od rozhodnutí pro Ownly. Ukázky vyučujícího jsou samostatné demonstrační projekty; nepřenášej je mechanicky ani nekopíruj jejich package names, názvy entit nebo staré verze knihoven.
- Při výběru řešení preferuj jednoduchý postup, který lze vyložit s pomocí probírané látky. Pokud funkce vyžaduje něco nad její rámec, předem vysvětli proč a navrhni nejmenší odůvodněné rozšíření.
- Výuka ukazuje také Compose, více aktivit, Firebase a REST API. To neznamená, že je musí Ownly použít.

## 3. Závazný technologický základ Ownly
- Kotlin, klasické Android Views, XML layouty, AndroidX, AppCompat, Material Components.
- Jedna MainActivity, hlavní sekce jako Fragments, ViewBinding.
- Lokální Room nad SQLite, KSP, Kotlin Coroutines a Flow.
- Gradle Kotlin DSL a Version Catalog v gradle/libs.versions.toml.
- Zachovej existující namespace/applicationId com.example.ownly a nastavení SDK. Stav při kontrole: minSdk 24, compileSdk/targetSdk 37, Room 2.8.5, KSP 2.3.13, AGP 9.4.1.
- Zdroj pravdy pro skutečné verze je aktuální Gradle konfigurace projektu. Aktualizaci závislostí neprováděj samovolně.
- Pozor na rozdíl Room: Wiki 009b uvádí Room 3.0.3 i starší větev Room 2.8.3, další příklady používají androidx.room3. Ownly má androidx.room (Room 2.8.5). Zachovej současnou kompatibilní verzi, její importy i API migrací; nemíchej Room 2 a Room 3. Přechod na Room 3 je samostatné rozhodnutí.
- Bez důvodu nezaváděj Compose, Flutter, React Native, Hilt/Dagger, Clean Architecture, více Gradle modulů nebo rozsáhlé vrstvy repository/use case. ViewModel je možný v odůvodněném případě, není nutný pro každý Fragment.
- Vývoj primárně ve VS Code, Android Studio pro SDK, AVD, náhledy XML, App Inspection a emulátor.

## 4. XML rozhraní, prostředky a styl (Wiki 000a–000g, 003, 005)
- Rozhraní vytvářej v res/layout; logiku v Kotlinu. ViewBinding preferuj oproti findViewById. Povolení buildFeatures.viewBinding již existuje; binding nevytvářej ručně.
- Pro jednoduché vertikální formuláře použij LinearLayout; pro složitější rozložení ConstraintLayout s vodorovnými i svislými vazbami. V ConstraintLayoutu použij 0dp pro rozměr mezi vazbami. FrameLayout/FragmentContainerView pro kontejnery; ScrollView má jednoho přímého potomka.
- Používej dp pro rozměry a mezery, sp pro písmo, wrap_content nebo match_parent dle kontextu. Vyhni se pevné výšce textů, absolutním souřadnicím a zbytečně hlubokému vnoření. Zohledni klávesnici, různé displeje i Edge-to-Edge; existující insets v MainActivity zachovej a nepřidávej dvojité odsazení.
- Viditelný text, hint, contentDescription, chyby i dialogy ulož do res/values/strings.xml. V XML používej @string/..., v Kotlinu getString(...) nebo setText(R.string...). Pro dynamický text používej formátovací argumenty. Uživatelská data nejsou string resources.
- Ownly má nyní výchozí anglické UI; drž jeho jazyk, pokud student nerozhodne jinak. Při lokalizaci zachovej stejné klíče a přidej např. values-cs/strings.xml. Anglické názvy tříd, metod a proměnných; XML zdroje, soubory a ID podle současné konvence snake_case.
- Pro statické ikony/grafiku používej res/drawable, názvy jen malými ASCII písmeny, číslicemi a podtržítky, nezačínej číslicí; např. ic_..., img_..., bg_.... Ikony opatři popisem pro čtečku obrazovky (dekorativní bez popisu).
- Paletu udržuj v colors.xml a themes.xml včetně values-night; preferuj atributy motivu jako ?attr/colorPrimary. Nepřepisuj vzhled celé aplikace kvůli jedné funkci. Při NoActionBar použij nadpis v XML, případně schválený MaterialToolbar.
- Používej běžné setOnClickListener, jednoduché pojmenované funkce a validaci vstupů; komentář má vysvětlovat hlavně netriviální postup.

## 5. Aktivity, fragmenty a navigace (Wiki 000h, 005, 007, 013a–b, 015)
- Zachovej stávající single-activity architekturu: MainActivity hostí HomeFragment, WardrobeFragment a OutfitsFragment v FragmentContainerView. Přepínání přes supportFragmentManager.beginTransaction().replace(...).commit(); výchozí fragment nastav jen, když savedInstanceState == null.
- Fragment má vlastní XML; pracuj v onViewCreated s bindingem konkrétního view. Dlouhodobou referenci na binding view uvolni v onDestroyView. Kolekce dat a callbacky vázej na viewLifecycleOwner; respektuj návrat zpět, rotaci a obnovu stavu.
- Tři hlavní sekce jsou vhodné pro spodní navigaci. Současné řešení nepřepisuj automaticky. Pokud student požádá o standardní Material navigaci, výuka 013b ukazuje BottomNavigationView, NavHostFragment, nav_graph.xml, položky res/menu se stejnými ID jako destinace, NavController a setupWithNavController. Drawer pouze při reálné potřebě dalších sekcí.
- Pro obrazovky uvnitř aplikace používej existující fragmenty/dialogy; pokud je nutná samostatná Activity, použij explicitní Intent, předávej stabilní ID a Activity zaregistruj v manifestu.
- Pro potvrzení mazání používej AlertDialog/MaterialAlertDialogBuilder s názvem položky, možností Zrušit a explicitním potvrzením. Sdílení/otevření webu případně přes implicitní Intent ACTION_SEND/ACTION_VIEW a systémový chooser.

## 6. Databáze a CRUD (Wiki 008a–c, 009a–i)
### Datový model a přístup
- Room je zdroj pravdy pro položky, kategorie a outfity. Data nemají existovat pouze v proměnných UI, SharedPreferences ani JSON souboru.
- Ve stávajícím balíčku data pokračuj v jednoduchém uspořádání: @Entity data class, rozhraní @Dao, abstraktní @Database : RoomDatabase. Jedna thread-safe instance AppDatabase.getDatabase(context) s applicationContext, bez vytváření databáze při každém kliknutí.
- Entita reprezentuje řádek, ID je stabilní @PrimaryKey(autoGenerate = true); zachovej typ Long a existující jména tabulek/sloupců. Cena je již uložena jako Long v haléřích, nikdy ji bez důvodu nepřeváděj na Double ani nepoužívej částku v korunách jako hodnotu sloupce.
- CREATE: @Insert suspend; READ: parametrizované @Query, u seznamu Flow<List<T>>; UPDATE: @Update suspend se stejným ID; DELETE: @Delete suspend po potvrzení. Neměň existující ID při editaci. Pro detail načti podle ID, pokud je potřeba aktuální stav.
- Validuj povinný název a nezápornou cenu před zápisem, bezpečně zpracuj neplatný formát. Zobraz prázdný stav a chyby. Po dobu zápisu zamez duplicitnímu odeslání; dialog zavři až po úspěchu.
- Pro budoucí vlastní kategorie a outfity navrhni nejdřív schéma a vztahy (kategorie–položky 1:N; outfit–oblečení M:N přes spojovací tabulku se stabilními ID). Zachovej stávající položky a převeď současné klíče kategorií promyšlenou migrací. O výchozích kategoriích a chování při jejich odstranění nerozhoduj bez odsouhlasení; nezaváděj zbytečné tabulky předčasně.

### Asynchronní práce, seznamy a hledání
- Nezablokuj UI: žádné Thread.sleep, runBlocking ani allowMainThreadQueries. Room suspend/Flow využívej z lifecycleScope; u Fragmentu viewLifecycleOwner.lifecycleScope + repeatOnLifecycle(STARTED). Ruční práci se soubory nebo synchronní I/O přepni na Dispatchers.IO; změny UI prováděj na hlavním vlákně. Ošetři výjimky a nezachytávej zrušení korutiny jako chybu.
- Wiki 009d–f používá RecyclerView + samostatný item XML + RecyclerView.Adapter/ViewHolder s ViewBinding. Pro rostoucí seznam oblečení/outfitů preferuj tento výukový vzor (seznam nebo mřížka; LayoutManager podle potřeby). Adapter jen zobrazuje data a předává kliknutí pomocí callbacků, např. onEditClick/onDeleteClick; databázové operace řeší Fragment. Převod současného jednoduchého seznamu udělej při práci na seznamu, ne bez požadavku.
- Pozoruj Flow z DAO a při změně aktualizuj adapter. Jednoduchý submitList je na úrovni výuky dostačující; ListAdapter/DiffUtil pouze když je prokazatelně užitečný. Nevkládej RecyclerView do nekonečně rostoucího ScrollView.
- Wiki 009i používá SearchView, MutableStateFlow a DAO s LIKE dotazem nad více poli. Pro Ownly hledej například v name a description a případně kombinuj s vybranou kategorií; dotazy parametrizuj. U prázdného dotazu zobraz příslušný seznam, při změně hledání zruš starý sběr (collectLatest/flatMapLatest či existující Job). UI výběru kategorie může podle situace používat Spinner a ArrayAdapter nebo současné kategorie.
- Rozlišuj stav obrazovky od persistence. DataStore je vhodný jen pro malé předvolby (např. preferované zobrazení); SharedPreferences se ve výuce ukazuje jako starší řešení. Pro Ownly jej nezaváděj bez konkrétní potřeby.

### Migrace a ochrana dat (009g–h)
- Při změně schématu zvyš version v @Database, napiš odpovídající Migration pro každou potřebnou cestu a registruj ji pomocí addMigrations(...).
- Použij API kompatibilní s Room 2; u nových NOT NULL sloupců zajisti vhodnou výchozí hodnotu a soulad SQL s definicí entity. Ověř upgrade již existující databáze (bez odinstalace), nejen čistou instalaci.
- Nemazat databázi, nemaž uživatelská data, neřeš migraci pomocí fallbackToDestructiveMigration ani odinstalací aplikace. V Android Studio použij App Inspection > Database Inspector ke kontrole tabulek, hodnot a verze (PRAGMA user_version).

## 7. Fotografie oblečení (Wiki 011 + 008a)
- Výukový vzor: Activity Result API registerForActivityResult(ActivityResultContracts.GetContent()) s image/*, bezpečná práce s nullable Uri a zobrazení v ImageView. Registruj launcher včas v životním cyklu Fragmentu, ne až uvnitř kliknutí; zrušení výběru není chyba a nesmí odstranit stávající fotku.
- Ownly potřebuje fotky trvale, ne pouze při aktuálním běhu. GetContent samo nezaručuje trvalý přístup k URI. Preferuj zkopírování vybraného obrázku do soukromého úložiště aplikace a uložení odkazu/cesty v Room. Pokud použiješ OpenDocument, ověř a zachovej trvalé oprávnění k URI. Výběr postupu vysvětli studentovi (jde o rozšíření ukázky).
- Neukládej velké bitmapy jako BLOB ani jako Base64 do textového sloupce; neukládej uživatelské fotky do res/drawable. Nepožaduj plošná přístupová oprávnění, pokud stačí systémový výběr.
- Zajisti zobrazení po restartu, placeholder pro chybějící snímek, přiměřenou velikost náhledu a bezpečnou výměnu/odstranění fotky spolu s logikou položky. Nemazat původní soubor dříve, než je změna bezpečně uložena. Časově náročné operace se soubory prováděj mimo UI.
- V emulátoru lze pro test použít JPG/PNG přetažený do Downloads.

## 8. Ostatní probrané technologie (pouze dle potřeby)
- 010a–c: Firebase / Cloud Firestore, dokumenty a kolekce, model, RecyclerView, snapshot listener, notifikace. Jsou vyučované, ale lokální Ownly je nepotřebuje. Nikdy nezaváděj veřejné read/write Firestore rules do reálné aplikace. U notifikací respektuj API 26 pro kanály a API 33+ pro oprávnění.
- 016a: základní GET pomocí URL().readText() na Dispatchers.IO a JSONObject, stav načítání a ošetření chyby.
- 016b: Retrofit + Gson pro složitější komunikaci — data class odpovědi, interface s @GET/suspend, sdílený Retrofit objekt a konvertor, volání v lifecycleScope, try/catch/finally, ProgressBar, oprávnění INTERNET. Nezaváděj síť ani další knihovny do Ownly, pokud nová funkce opravdu nevyžaduje API.
- 001, 003, 012: základy SDK/AVD/Gradle, životní cyklus Activity, posluchače událostí, kolekce, bezpečná konverze hodnot, jednoduché Kotlin funkce, val/var, when a null safety.
- 000z: až v závěru řeš vlastní adaptivní launcher ikonu, versionCode/versionName, signed APK nebo AAB. APK je vhodný pro školní odevzdání; publikování a podepisování jen po dohodě. Necommituj local.properties, klíče, hesla ani keystore.

## 9. Stav projektu a navazující práce
Snapshot k 26. 12. 2026 (podle zdrojových souborů, nikoli nového spuštění emulátoru; před každým úkolem zkontroluj aktuální stav):
- MainActivity a tři fragmenty existují; Home a Outfits jsou zatím jednoduché obrazovky. Wardrobe obsahuje 6 předdefinovaných kategorií, detail kategorie, seznam a přidání/editaci/mazání pomocí dialogu.
- AppDatabase, ClothingItem, ClothingDao v data; Room databáze ownly.db verze 1, tabulka clothing_items; reaktivní čtení seznamu a základní CRUD jsou v kódu. Výběr kategorií je zatím statický.
- Výchozí model obsahuje id, name, category, description, purchasePriceInMinorUnits. Ukládání fotek, vlastní dynamické kategorie, trvalé outfity a hledání nejsou zatím implementovány.
- Navazuj po malých krocích: ověř základní CRUD; pokud je to relevantní, přidej RecyclerView; navrhni a implementuj vlastní kategorie s migrací; fotografie; outfity; vyhledávání/filtrování; testy a finální dokumentace. Pořadí uprav podle požadavku studenta; nerozpracovávej vše najednou.

## 10. Pracovní pravidla pro Codex
1. Nejprve zkontroluj aktuální zadání, git status, stávající soubory a relevantní sekci tohoto AGENTS.md. Zachovej změny, které jsi nevytvořil.
2. Větší změnu předem stručně vysvětli (co, proč, kapitola PMA). Při běžné dílčí změně postupuj rovnou; nevyžaduj zbytečné potvrzení.
3. Doplň novou funkci co nejmenšími čitelnými změnami, drž se stávajících názvů, designu a architektury. Nepřidávej nepotřebné knihovny a vedlejší funkce, nevytvářej celý nový projekt ani nekopíruj výukovou aplikaci.
4. Výuku ber jako referenci; vysvětluj česky, používej správné technické termíny a na požádání popiš kód krok za krokem. Každou novou třídu/layer musí student umět obhájit.
5. Ověřuj změny v kořeni projektu přes Gradle Wrapper: na Windows .\gradlew.bat :app:assembleDebug (dle změny také :app:testDebugUnitTest a :app:lintDebug). Emulátor/telefon použij, je-li dostupný. Nezaměňuj úspěšný build za otestování UI.
6. Pro novou funkci ověř běžný scénář i chyby: prázdný seznam, neplatný vstup, zrušení, navigace/zpět, znovuotevření aplikace, zachování dat; při migraci ověř stávající instalaci. Pokud test neproběhl nebo chybí SDK/síť, výslovně to uveď.
7. Po úpravě stručně shrň změněné soubory, využitý princip PMA a výsledek ověření. Uveď další logický krok, nikoli smyšlený stav.
8. Git commit/push, změnu applicationId, publikaci aplikace nebo destruktivní operace prováděj jen na výslovný pokyn. Pro odevzdání připrav originální Wiki Ownly vysvětlující jeho vlastní postup, datový model, CRUD, navigaci, fotografie/outfity, testování a spuštění. Necituj ukázkový kód jako vlastní implementaci.