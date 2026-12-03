package cz.promptlab.h3video.data

object SbZnackaZaberu {

    val ZNACKA = Regex("""(?m)(?:^|(?<=detailed_description:))[ \t]*\[Shot\s*(\d+)]""")
}
