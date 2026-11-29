package com.example.blinkmorse

enum class TextAssistLanguage {
    OFF, BOTH, EN, FIL;

    companion object {
        fun fromStoredValue(value: String?): TextAssistLanguage =
            values().firstOrNull { it.name == value } ?: BOTH
    }
}

enum class ShortcutLanguage { EN, FIL }

enum class ShortcutCategory(val displayTitle: String) {
    NEEDS("BASIC NEEDS"),
    COMFORT("PAIN & COMFORT"),
    FAMILY("CAREGIVER & FAMILY"),
    COMMON("COMMON & FEELINGS")
}

data class ShortcutEntry(
    val shortcut: String,
    val expansion: String,
    val language: ShortcutLanguage,
    val category: ShortcutCategory,
)

object ShortcutDictionary {
    val entries: List<ShortcutEntry> = buildList {
        fun add(language: ShortcutLanguage, category: ShortcutCategory, pairs: String) {
            pairs.trimIndent().lines().forEach { line ->
                val (shortcut, expansion) = line.trim().split("=", limit = 2)
                add(ShortcutEntry(shortcut, expansion, language, category))
            }
        }

        add(ShortcutLanguage.EN, ShortcutCategory.NEEDS, """
            ND=NEED
            WTR=WATER
            THRSTY=THIRSTY
            HNGRY=HUNGRY
            FD=FOOD
            DRNK=DRINK
            MED=MEDICINE
            MEDS=MEDICINE
            BTHRM=BATHROOM
            TLT=TOILET
            SCTN=SUCTION
            OXY=OXYGEN
            BLNKT=BLANKET
            PLW=PILLOW
            GLSS=GLASSES
            PHN=PHONE
            CHRG=CHARGE
        """)
        add(ShortcutLanguage.FIL, ShortcutCategory.NEEDS, """
            TBG=TUBIG
            TUBG=TUBIG
            GTM=GUTOM
            UHW=UHAW
            GMT=GAMOT
            BNYO=BANYO
            KMT=KUMOT
            UNN=UNAN
            HGA=HIGA
            INM=INOM
            KLNGN=KAILANGAN
            KLGN=KAILANGAN
            PWS=PAWIS
            BHS=BIHIS
            LPN=LAMPIN
            HNGN=HANGIN
            KN=KAIN
        """)
        add(ShortcutLanguage.EN, ShortcutCategory.COMFORT, """
            PN=PAIN
            HRT=HURT
            HRTS=HURTS
            HD=HEAD
            HDCH=HEADACHE
            BCK=BACK
            NCK=NECK
            CHST=CHEST
            STMCH=STOMACH
            EYS=EYES
            CLD=COLD
            HT=HOT
            ITCH=ITCHY
            TRD=TIRED
            SLP=SLEEP
            SLPY=SLEEPY
            DZY=DIZZY
            BRTH=BREATHE
            MV=MOVE
            TRN=TURN
            ADJ=ADJUST
            LGHT=LIGHT
            DRK=DARK
            NSY=NOISY
            QT=QUIET
            AC=AIRCON
            FN=FAN
        """)
        add(ShortcutLanguage.FIL, ShortcutCategory.COMFORT, """
            SKT=SAKIT
            MSKT=MASAKIT
            LKD=LIKOD
            DBDB=DIBDIB
            TYN=TIYAN
            LMG=LAMIG
            MLMG=MALAMIG
            INT=INIT
            MINT=MAINIT
            KTI=KATI
            MKTI=MAKATI
            PGD=PAGOD
            ANTK=ANTOK
            TLOG=TULOG
            HLO=HILO
            NHLO=NAHILO
            HNG=HINGA
            GLW=GALAW
            AYS=AYOS
            ILW=ILAW
            INGY=INGAY
            THMK=TAHIMIK
            EFN=ELECTRIC FAN
        """)
        add(ShortcutLanguage.EN, ShortcutCategory.FAMILY, """
            HLP=HELP
            PLS=PLEASE
            THX=THANK YOU
            TY=THANK YOU
            THKS=THANKS
            SRY=SORRY
            LV=LOVE
            ILY=I LOVE YOU
            FAM=FAMILY
            DOC=DOCTOR
            NRS=NURSE
            CG=CAREGIVER
            CLL=CALL
            CM=COME
            WT=WAIT
            HR=HERE
            NW=NOW
            LTR=LATER
            SN=SOON
            GD=GOOD
            MRNG=MORNING
            NGHT=NIGHT
            TC=TAKE CARE
            OKY=OKAY
        """)
        add(ShortcutLanguage.FIL, ShortcutCategory.FAMILY, """
            TLNG=TULONG
            PKI=PAKI
            SLMT=SALAMAT
            PSNSY=PASENSYA
            MHL=MAHAL
            MLK=MAHAL KITA
            PMLY=PAMILYA
            DKTR=DOKTOR
            TWG=TAWAG
            TWGN=TAWAGIN
            HNTY=HINTAY
            SGLT=SAGLIT
            DT=DITO
            NGYN=NGAYON
            MMY=MAMAYA
            BKS=BUKAS
            UMG=UMAGA
            GBI=GABI
            INGT=INGAT
            KMST=KUMUSTA
            NNY=NANAY
            TTY=TATAY
            KPTD=KAPATID
            TLGA=TALAGA
        """)
        add(ShortcutLanguage.EN, ShortcutCategory.COMMON, """
            WNT=WANT
            HV=HAVE
            CNT=CANT
            DNT=DONT
            KNW=KNOW
            THNK=THINK
            FL=FEEL
            HPY=HAPPY
            SD=SAD
            SCRD=SCARED
            WRD=WORRIED
            MR=MORE
            LSS=LESS
            STP=STOP
            STRT=START
            OPN=OPEN
            CLS=CLOSE
            CHK=CHECK
            SHW=SHOW
            WTCH=WATCH
            MSC=MUSIC
            PRY=PRAY
            TDY=TODAY
            TMRW=TOMORROW
            MSG=MESSAGE
            TXT=TEXT
            BCZ=BECAUSE
            ABT=ABOUT
            WTH=WITH
            FRM=FROM
            BTR=BETTER
            WRS=WORSE
        """)
        add(ShortcutLanguage.FIL, ShortcutCategory.COMMON, """
            GST=GUSTO
            AYW=AYAW
            PWD=PWEDE
            PWDE=PWEDE
            HND=HINDI
            DPT=DAPAT
            ALM=ALAM
            ISP=ISIP
            RMDM=RAMDAM
            MSY=MASAYA
            MLKT=MALUNGKOT
            TKT=TAKOT
            KBA=KABA
            DGDG=DAGDAG
            BWS=BAWAS
            TGL=TIGIL
            SML=SIMULA
            BKSN=BUKSAN
            SR=SARA
            TGN=TINGNAN
            NND=NOOD
            DSL=DASAL
            KHPN=KAHAPON
            KSI=KASI
            PR=PARA
            KSMA=KASAMA
            MBT=MABUTI
            MLALA=MALALA
            SBR=SOBRA
            KNT=KONTI
            WLA=WALA
            MRN=MERON
            ASN=ASAAN
        """)
    }

    val byShortcut: Map<String, ShortcutEntry> = entries.associateBy { it.shortcut }

    val protectedWords: Set<String> = setOf(
        "PO", "OPO", "KO", "MO", "KA", "NA", "PA", "SA", "NG", "BA", "AY", "AT",
        "OO", "SI", "NI", "DI", "DIN", "RIN", "RAW", "DAW", "MAN", "MAY", "ANG",
        "MGA", "ITO", "YAN", "YUN", "AKO", "IKAW", "SIYA", "KAMI", "TAYO", "KAYO",
        "SILA", "KITA", "LANG", "MUNA", "SANA", "PALA", "ULO", "MATA", "UPO", "KAIN",
        "INOM", "PAA", "ATE", "KUYA", "MAMA", "PAPA", "LOLA", "LOLO", "TITA", "TITO",
        "SOS", "YES", "NO", "OK", "IN", "ON", "UP", "ME", "MY", "WE", "HE", "HI",
        "SO", "TO", "DO", "GO", "BE", "BY", "OF", "OR", "IF", "IS", "IT", "AM", "AN",
        "AS", "US", "NOT", "AND", "FOR", "YOU", "ARE", "ALL", "BAD", "BED", "BIG",
        "CAN", "DAY", "EAT", "EYE", "FAN", "HOT", "ILL", "LEG", "LOW", "MOM", "DAD",
        "NOW", "OFF", "OLD", "ONE", "OUT", "PEE", "PUT", "RED", "RUN", "SAD", "SAY",
        "SEE", "SIT", "TEA", "THE", "TOO", "TRY", "TWO", "USE", "WAY", "WET", "WHO",
        "WHY", "CR"
    )

    val EN_WORDS: Set<String> = setOf(
        "A", "I", "THE", "AND", "YOU", "YES", "NO", "OK", "HELP", "NEED", "WATER",
        "THIRSTY", "HUNGRY", "FOOD", "DRINK", "MEDICINE", "BATHROOM", "TOILET",
        "SUCTION", "OXYGEN", "BLANKET", "PILLOW", "GLASSES", "PHONE", "CHARGE", "PAIN",
        "HURT", "HEAD", "HEADACHE", "BACK", "NECK", "CHEST", "STOMACH", "EYES", "COLD",
        "HOT", "ITCHY", "TIRED", "SLEEP", "SLEEPY", "DIZZY", "BREATHE", "MOVE", "TURN",
        "ADJUST", "LIGHT", "DARK", "NOISY", "QUIET", "AIRCON", "FAN", "PLEASE", "THANK",
        "THANKS", "SORRY", "LOVE", "FAMILY", "DOCTOR", "NURSE", "CAREGIVER", "CALL",
        "COME", "WAIT", "HERE", "NOW", "LATER", "SOON", "GOOD", "MORNING", "NIGHT",
        "OKAY", "WANT", "HAVE", "CANT", "DONT", "KNOW", "THINK", "FEEL", "HAPPY", "SAD",
        "SCARED", "WORRIED", "MORE", "LESS", "STOP", "START", "OPEN", "CLOSE", "CHECK",
        "SHOW", "WATCH", "MUSIC", "PRAY", "TODAY", "TOMORROW", "MESSAGE", "TEXT",
        "BECAUSE", "ABOUT", "WITH", "FROM", "BETTER", "WORSE",
        "HOME", "HOLD", "LATE", "DONE", "FINE", "HAND", "ARM", "FOOT", "FEET", "DOOR",
        "ROOM", "TIME", "NAME", "LONG", "FAST", "SLOW", "WARM", "COOL", "LOUD", "SOFT",
        "FULL", "EMPTY"
    ) + entries
        .filter { it.language == ShortcutLanguage.EN }
        .flatMap { it.expansion.split(' ') }

    val FIL_WORDS: Set<String> = setOf(
        "PO", "OPO", "OO", "HINDI", "AKO", "IKAW", "SIYA", "KAMI", "TAYO",
        "KAYO", "SILA", "ITO", "YAN", "YUN", "ANG", "MGA", "KITA", "LANG", "MUNA",
        "SANA", "PALA", "TUBIG", "GUTOM", "UHAW", "GAMOT", "BANYO", "KUMOT", "UNAN",
        "HIGA", "INOM", "KAILANGAN", "PAWIS", "BIHIS", "LAMPIN", "HANGIN", "KAIN",
        "SAKIT", "MASAKIT", "LIKOD", "DIBDIB", "TIYAN", "LAMIG", "MALAMIG", "INIT",
        "MAINIT", "KATI", "MAKATI", "PAGOD", "ANTOK", "TULOG", "HILO", "NAHILO",
        "HINGA", "GALAW", "AYOS", "ILAW", "INGAY", "TAHIMIK", "TULONG", "PAKI",
        "SALAMAT", "PASENSYA", "MAHAL", "PAMILYA", "DOKTOR", "TAWAG", "TAWAGIN",
        "HINTAY", "SAGLIT", "DITO", "NGAYON", "MAMAYA", "BUKAS", "UMAGA", "GABI",
        "INGAT", "KUMUSTA", "NANAY", "TATAY", "KAPATID", "TALAGA", "GUSTO", "AYAW",
        "PWEDE", "DAPAT", "ALAM", "ISIP", "RAMDAM", "MASAYA", "MALUNGKOT", "TAKOT",
        "KABA", "DAGDAG", "BAWAS", "TIGIL", "SIMULA", "BUKSAN", "SARA", "TINGNAN",
        "NOOD", "DASAL", "KAHAPON", "KASI", "PARA", "KASAMA", "MABUTI", "MALALA",
        "SOBRA", "KONTI", "WALA", "MERON", "ASAAN", "ULO",
        "BAKIT", "KAYA", "SABI", "KANIN", "DALA", "ANO", "SINO", "SAAN", "KAILAN",
        "PAANO", "NAIS", "TUBO", "SIRA", "HAPON", "TANGHALI"
    ) + protectedWords.filter {
        it in setOf(
            "KO", "MO", "KA", "NA", "PA", "SA", "NG", "BA", "AY", "AT", "SI", "NI",
            "DI", "DIN", "RIN", "RAW", "DAW", "MAN", "MAY", "MATA", "UPO", "PAA",
            "ATE", "KUYA", "MAMA", "PAPA", "LOLA", "LOLO", "TITA", "TITO"
        )
    } + entries
        .filter { it.language == ShortcutLanguage.FIL }
        .flatMap { it.expansion.split(' ') }
}

val PROTECTED_WORDS: Set<String> get() = ShortcutDictionary.protectedWords
val EN_WORDS: Set<String> get() = ShortcutDictionary.EN_WORDS
val FIL_WORDS: Set<String> get() = ShortcutDictionary.FIL_WORDS
