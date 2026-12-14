# R8 v plném režimu. Knihovny (OkHttp, Okio, Media3, Compose) si vlastní pravidla
# přinášejí samy, takže tady je jen to, co se týká přímo této aplikace.

# Vstupní body deklarované v manifestu si R8 drží sám (Activity, Service,
# Application, FileProvider), proto pro ně žádná pravidla nejsou potřeba.

# org.json je součást systému Androidu, ne knihovna v APK.
-dontwarn org.json.**

# OkHttp volitelně sahá po věcech, které v appce nejsou (Conscrypt, BouncyCastle,
# GraalVM). Bez tohoto by R8 hlásil varování na chybějící třídy.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# Zachovat čitelné názvy zdrojových souborů a řádků v případném pádu.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# PdfBox pro Android (5.20): JPEG 2000 dekodér je volitelný a v appce není.
-dontwarn com.gemalto.jp2.**
-dontwarn com.tom_roush.pdfbox.filter.JPXFilter

# Čekající běhy na disku (8.11, engine.TrvalaFronta): zadání běhu se zapisuje a čte kodekem nad reflexí
# (beh.JsonKodek). Ten potřebuje původní jména tříd a polí, konstruktory včetně toho s výchozími hodnotami,
# typy seznamů a map (Signature) a jména parametrů konstruktorů (MethodParameters). Bez těchto pravidel se
# ve vydané verzi čekající běh na disk nezapíše. Které třídy sem patří, hlídá test R8ZadaniBehu811Test.
-keepattributes Signature,MethodParameters
-keep class cz.promptlab.h3video.data.** { *; }
-keep class cz.promptlab.h3video.beh.ZadaniBehu { *; }
-keep class cz.promptlab.h3video.comfy.SbRegenBuilder$Replika { *; }
# Kodek je pozná podle jména.
-keep class kotlin.Pair { *; }
-keep class kotlin.Triple { *; }
-keep class kotlin.jvm.internal.DefaultConstructorMarker { *; }

# Doplňkový přepisovač (data.DoplnkovyPrepisovac): zdroj se hledá přes Class.forName a pole
# INSTANCE, R8 ho jinak zahodí nebo přejmenuje. Bez té třídy v sestavení pravidlo nic nedělá.
-keep class cz.promptlab.h3video.doplnek.** { *; }
