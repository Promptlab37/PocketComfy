package cz.promptlab.h3video.beh

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.GenericArrayType
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.TypeVariable
import java.lang.reflect.WildcardType
import java.util.concurrent.ConcurrentHashMap

object JsonKodek {

    class KodekChyba(zprava: String) : IllegalArgumentException(zprava)

    private const val TYP = "@typ"
    private const val BALIK = "cz.promptlab.h3video."

    fun naJson(hodnota: Any): JSONObject = koduj(hodnota, hodnota.javaClass) as? JSONObject
        ?: throw KodekChyba("${hodnota.javaClass.simpleName} není objekt.")

    fun <T : Any> zJson(j: JSONObject, cls: Class<T>): T = cls.cast(dekoduj(j, cls, "$"))

    inline fun <reified T : Any> zJson(j: JSONObject): T = zJson(j, T::class.java)

    fun popisTridy(cls: Class<*>): JSONObject {
        val p = popis(cls)
        val vychozi = runCatching { naJson(zJson(JSONObject(), cls)) }.getOrNull()
        val pole = JSONArray()
        for (f in p.pole) {
            val c = surova(f.genericType)
            val o = JSONObject().put("jmeno", f.name).put("typ", popisTypu(f.genericType))
            if (c.isEnum) o.put("vycet", JSONArray(c.enumConstants.map { (it as Enum<*>).name }))
            val prvek = if (Collection::class.java.isAssignableFrom(c)) surova(argument(f.genericType, 0)) else null
            if (prvek != null && prvek.isEnum) o.put("vycet", JSONArray(prvek.enumConstants.map { (it as Enum<*>).name }))
            if (vychozi != null && vychozi.has(f.name)) o.put("vychozi", vychozi.get(f.name))
            pole.put(o)
        }
        return JSONObject().put("trida", cls.simpleName).put("pole", pole)

            .put("vychozi", vychozi ?: JSONObject.NULL)
    }

    private fun popisTypu(t: Type): String {
        val c = surova(t)
        return when {
            c == String::class.java -> "text"
            c == Boolean::class.javaPrimitiveType || c == java.lang.Boolean::class.java -> "ano/ne"
            c == Int::class.javaPrimitiveType || c == Long::class.javaPrimitiveType ||
                c == java.lang.Integer::class.java || c == java.lang.Long::class.java -> "cele cislo"
            c == Float::class.javaPrimitiveType || c == Double::class.javaPrimitiveType ||
                c == java.lang.Float::class.java || c == java.lang.Double::class.java -> "cislo"
            c.isEnum -> "vycet"
            c == File::class.java -> "soubor"
            Collection::class.java.isAssignableFrom(c) -> "seznam<" + popisTypu(argument(t, 0)) + ">"
            Map::class.java.isAssignableFrom(c) -> "mapa<" + popisTypu(argument(t, 0)) + "," + popisTypu(argument(t, 1)) + ">"
            else -> c.simpleName
        }
    }

    private class Popis(
        val pole: List<Field>,
        val konstruktor: Constructor<*>,

        val sVychozimi: Constructor<*>?,
    )

    private val popisy = ConcurrentHashMap<Class<*>, Popis>()

    private fun popis(cls: Class<*>): Popis = popisy.getOrPut(cls) {
        val pole = cls.declaredFields.filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
        val konstruktory = cls.declaredConstructors.filter { !it.isSynthetic }

        val podleJmen = konstruktory.mapNotNull { c -> polePodleJmen(c, pole)?.let { c to it } }
            .maxByOrNull { it.first.parameterCount }

        val (k, vybrana) = podleJmen ?: konstruktory.filter { c ->
            val p = c.parameterTypes
            p.size <= pole.size && p.indices.all { p[it] == pole[it].type }
        }.maxByOrNull { it.parameterCount }?.let { it to pole.take(it.parameterCount) }
            ?: throw KodekChyba("${cls.name}: nenašel jsem primární konstruktor.")
        val n = k.parameterCount
        val masek = (n + 31) / 32
        val sV = cls.declaredConstructors.firstOrNull { c ->
            c.isSynthetic && c.parameterCount == n + masek + 1 &&
                c.parameterTypes.last().name == "kotlin.jvm.internal.DefaultConstructorMarker" &&
                (0 until n).all { c.parameterTypes[it] == k.parameterTypes[it] }
        }
        vybrana.forEach { it.isAccessible = true }
        k.isAccessible = true
        sV?.isAccessible = true
        Popis(vybrana, k, sV)
    }

    private fun polePodleJmen(c: Constructor<*>, pole: List<Field>): List<Field>? {
        val vybrana = ArrayList<Field>()
        for (p in c.parameters) {
            if (!p.isNamePresent) return null
            vybrana += pole.firstOrNull { it.name == p.name && it.type == p.type } ?: return null
        }
        return vybrana
    }

    private fun znama(cls: Class<*>): Boolean =
        cls.name.startsWith(BALIK) || cls.name == "kotlin.Pair" || cls.name == "kotlin.Triple"

    private fun jeObjekt(cls: Class<*>): Field? =
        runCatching { cls.getDeclaredField("INSTANCE") }.getOrNull()?.takeIf { Modifier.isStatic(it.modifiers) && it.type == cls }

    private fun koduj(h: Any?, deklarovany: Type): Any = when (h) {
        null -> JSONObject.NULL
        is String, is Boolean, is Int, is Long, is Short, is Byte -> h

        is Float -> if (h.isFinite()) h.toString().toBigDecimal() else throw KodekChyba("Číslo $h nejde do JSON.")
        is Double -> if (h.isFinite()) h else throw KodekChyba("Číslo $h nejde do JSON.")
        is Char -> h.toString()
        is Enum<*> -> h.name
        is File -> h.path
        is Collection<*> -> JSONArray().also { a -> val t = argument(deklarovany, 0); h.forEach { a.put(koduj(it, t)) } }
        is Map<*, *> -> JSONObject().also { o ->
            val t = argument(deklarovany, 1)
            h.forEach { (k, v) -> o.put(klic(k), koduj(v, t)) }
        }

        else -> if (surova(deklarovany) == Any::class.java && !znama(h.javaClass)) JSONObject.NULL
        else kodujObjekt(h, deklarovany)
    }

    private fun klic(k: Any?): String = when (k) {
        null -> throw KodekChyba("Mapa s klíčem null nejde do JSON.")
        is Enum<*> -> k.name
        is File -> k.path
        else -> k.toString()
    }

    private fun kodujObjekt(h: Any, deklarovany: Type): JSONObject {
        val cls = h.javaClass
        if (!znama(cls)) throw KodekChyba("Typ ${cls.name} kodek neumí.")
        val o = JSONObject()

        if (surova(deklarovany) != cls) o.put(TYP, cls.name)
        if (jeObjekt(cls) != null) return o.put(TYP, cls.name)
        val p = popis(cls)
        val promenne = promenneTypu(deklarovany, cls)
        for (f in p.pole) o.put(f.name, koduj(f.get(h), vyres(f.genericType, promenne)))
        return o
    }

    private fun dekoduj(j: Any?, typ: Type, cesta: String): Any? {
        if (j == null || j == JSONObject.NULL) return null
        val cls = surova(typ)
        return when {
            cls == String::class.java -> j as? String ?: j.toString()
            cls == Boolean::class.javaPrimitiveType || cls == java.lang.Boolean::class.java -> when (j) {
                is Boolean -> j
                is String -> j.toBooleanStrictOrNull() ?: throw KodekChyba("$cesta: čekám true/false.")
                else -> throw KodekChyba("$cesta: čekám true/false.")
            }
            cls == Int::class.javaPrimitiveType || cls == java.lang.Integer::class.java -> cislo(j, cesta).toInt()
            cls == Long::class.javaPrimitiveType || cls == java.lang.Long::class.java -> cislo(j, cesta).toLong()
            cls == Float::class.javaPrimitiveType || cls == java.lang.Float::class.java -> cislo(j, cesta).toFloat()
            cls == Double::class.javaPrimitiveType || cls == java.lang.Double::class.java -> cislo(j, cesta).toDouble()
            cls == Short::class.javaPrimitiveType || cls == java.lang.Short::class.java -> cislo(j, cesta).toShort()
            cls == Char::class.javaPrimitiveType || cls == java.lang.Character::class.java -> j.toString().firstOrNull() ?: ' '
            cls.isEnum -> {
                val jmeno = j.toString()
                cls.enumConstants.firstOrNull { (it as Enum<*>).name == jmeno }
                    ?: nahradaOdebrane(cls, jmeno)
                    ?: throw KodekChyba("$cesta: neznámá hodnota „$jmeno“ (umím ${cls.enumConstants.joinToString { (it as Enum<*>).name }}).")
            }
            cls == File::class.java -> File(j.toString())
            Set::class.java.isAssignableFrom(cls) -> pole(j, typ, cesta).toCollection(LinkedHashSet())
            Collection::class.java.isAssignableFrom(cls) || cls == Iterable::class.java -> pole(j, typ, cesta)
            Map::class.java.isAssignableFrom(cls) -> {
                val o = j as? JSONObject ?: throw KodekChyba("$cesta: čekám objekt.")
                val tk = argument(typ, 0)
                val tv = argument(typ, 1)
                val klicVycet = surova(tk).takeIf { it.isEnum }
                LinkedHashMap<Any?, Any?>().also { m ->
                    for (k in o.keySet()) {

                        if (klicVycet != null && klicVycet.enumConstants.none { (it as Enum<*>).name == k } &&
                            nahradaOdebrane(klicVycet, k) != null) continue
                        m[dekoduj(k, tk, "$cesta.$k")] = dekoduj(o.get(k), tv, "$cesta.$k")
                    }
                }
            }
            else -> dekodujObjekt(j as? JSONObject ?: throw KodekChyba("$cesta: čekám objekt."), typ, cesta)
        }
    }

    private val ODEBRANE: Map<Class<*>, Pair<Set<String>, Any>> = mapOf(
        cz.promptlab.h3video.data.EditMotor::class.java to (setOf("KLEIN", "MING") to cz.promptlab.h3video.data.EditMotor.QWEN21),
        cz.promptlab.h3video.data.InpaintModel::class.java to (setOf("KLEIN") to cz.promptlab.h3video.data.InpaintModel.FILL),
    )

    fun nahradaOdebrane(cls: Class<*>, jmeno: String): Any? =
        ODEBRANE[cls]?.takeIf { jmeno in it.first }?.second

    private fun cislo(j: Any, cesta: String): Number = when (j) {
        is Number -> j
        is String -> j.toBigDecimalOrNull() ?: throw KodekChyba("$cesta: čekám číslo.")
        else -> throw KodekChyba("$cesta: čekám číslo.")
    }

    private fun pole(j: Any, typ: Type, cesta: String): MutableList<Any?> {
        val a = j as? JSONArray ?: throw KodekChyba("$cesta: čekám pole.")
        val t = argument(typ, 0)
        return (0 until a.length()).mapTo(ArrayList()) { dekoduj(a.get(it), t, "$cesta[$it]") }
    }

    private fun dekodujObjekt(o: JSONObject, typ: Type, cesta: String): Any {
        val deklarovana = surova(typ)
        val cls: Class<*> = o.optString(TYP).takeIf { it.isNotEmpty() }?.let { jmeno ->
            if (!jmeno.startsWith(BALIK)) throw KodekChyba("$cesta: typ $jmeno není z jádra.")
            val c = runCatching { Class.forName(jmeno, false, JsonKodek::class.java.classLoader) }.getOrNull()
                ?: throw KodekChyba("$cesta: neznámý typ $jmeno.")
            if (!deklarovana.isAssignableFrom(c)) throw KodekChyba("$cesta: typ $jmeno sem nepatří.")
            c
        } ?: deklarovana
        jeObjekt(cls)?.let { return it.get(null) }
        if (!znama(cls)) throw KodekChyba("$cesta: typ ${cls.name} kodek neumí.")
        if (cls.isInterface || Modifier.isAbstract(cls.modifiers))
            throw KodekChyba("$cesta: u typu ${cls.simpleName} chybí „$TYP“.")
        val p = popis(cls)
        val promenne = promenneTypu(typ, cls)
        val n = p.pole.size
        val hodnoty = arrayOfNulls<Any?>(n)
        val masky = IntArray((n + 31) / 32)
        p.pole.forEachIndexed { i, f ->
            if (o.has(f.name)) {
                val v = dekoduj(o.get(f.name), vyres(f.genericType, promenne), "$cesta.${f.name}")
                if (v == null && f.type.isPrimitive) throw KodekChyba("$cesta.${f.name}: nesmí být null.")
                hodnoty[i] = v
            } else {
                if (p.sVychozimi == null) throw KodekChyba("$cesta: chybí „${f.name}“.")
                masky[i / 32] = masky[i / 32] or (1 shl (i % 32))
                hodnoty[i] = prazdna(f.type)
            }
        }
        return try {
            if (masky.all { it == 0 }) p.konstruktor.newInstance(*hodnoty)
            else p.sVychozimi!!.newInstance(*hodnoty, *masky.toTypedArray(), null)
        } catch (e: java.lang.reflect.InvocationTargetException) {
            val pricina = e.targetException

            throw KodekChyba("$cesta: ${pricina.message ?: pricina.javaClass.simpleName}")
        }
    }

    private fun prazdna(t: Class<*>): Any? = when (t) {
        Boolean::class.javaPrimitiveType -> false
        Int::class.javaPrimitiveType -> 0
        Long::class.javaPrimitiveType -> 0L
        Float::class.javaPrimitiveType -> 0f
        Double::class.javaPrimitiveType -> 0.0
        Short::class.javaPrimitiveType -> 0.toShort()
        Byte::class.javaPrimitiveType -> 0.toByte()
        Char::class.javaPrimitiveType -> ' '
        else -> null
    }

    private fun surova(t: Type): Class<*> = when (t) {
        is Class<*> -> t
        is ParameterizedType -> t.rawType as Class<*>
        is WildcardType -> surova(t.upperBounds.firstOrNull() ?: Any::class.java)
        is GenericArrayType -> Array<Any>::class.java
        is TypeVariable<*> -> surova(t.bounds.firstOrNull() ?: Any::class.java)
        else -> Any::class.java
    }

    private fun argument(t: Type, i: Int): Type = when (t) {
        is ParameterizedType -> t.actualTypeArguments.getOrNull(i)?.let { a ->
            if (a is WildcardType) a.upperBounds.firstOrNull() ?: Any::class.java else a
        } ?: Any::class.java
        is WildcardType -> argument(t.upperBounds.firstOrNull() ?: Any::class.java, i)
        else -> Any::class.java
    }

    private fun promenneTypu(t: Type, cls: Class<*>): Map<String, Type> {
        val pt = t as? ParameterizedType ?: return emptyMap()
        if (pt.rawType != cls) return emptyMap()
        return cls.typeParameters.mapIndexed { i, v -> v.name to argument(pt, i) }.toMap()
    }

    private fun vyres(t: Type, promenne: Map<String, Type>): Type = when (t) {
        is TypeVariable<*> -> promenne[t.name] ?: t
        is ParameterizedType -> if (promenne.isEmpty()) t else object : ParameterizedType {
            override fun getActualTypeArguments(): Array<Type> = t.actualTypeArguments.map { vyres(it, promenne) }.toTypedArray()
            override fun getRawType(): Type = t.rawType
            override fun getOwnerType(): Type? = t.ownerType
        }
        is WildcardType -> vyres(t.upperBounds.firstOrNull() ?: Any::class.java, promenne)
        else -> t
    }
}
