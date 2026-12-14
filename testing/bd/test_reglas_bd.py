"""
Pruebas de la base de datos (Sprint 03): reglas multi-barbero, casos 1-7 de la
guía de pruebas y migración desde el Sprint 02.

Requisitos: MariaDB local, usuario con permisos (por defecto bh/bh) y
    pip install pymysql pytest
Ejecución (desde la raíz del proyecto):
    pytest -v testing/bd/test_reglas_bd.py
Cada prueba recrea la BD a partir de database/barberhub.sql, así que son
independientes. El "ahora" se fija a jueves 14/01/2027 09:00 con p_ahora.
"""
import os
import pathlib
import subprocess
import threading

import pymysql
import pytest

RAIZ = pathlib.Path(__file__).resolve().parents[2]
BD = os.environ.get("BH_DB", "barberhub")
USUARIO = os.environ.get("BH_DB_USER", "bh")
CLAVE = os.environ.get("BH_DB_PASS", "bh")
AHORA = "2027-01-14 09:00:00"          # jueves
DIA = "2027-01-14"
LAURA = 1                              # recepción
ALEX, IVAN, JORDI, DANI, LAIA = 2, 3, 6, 9, 10
CARLOS, RUBEN, MATEO, SERGI = 1, 2, 3, 4
CORTE, FADE, CORTE_BARBA = 1, 2, 3


def ejecutar_script(ruta):
    with open(ruta, "rb") as f:
        subprocess.run(["mariadb", "-u", USUARIO, f"-p{CLAVE}"], stdin=f, check=True,
                       stdout=subprocess.DEVNULL)


def conectar():
    return pymysql.connect(host="localhost", user=USUARIO, password=CLAVE, database=BD,
                           autocommit=True, cursorclass=pymysql.cursors.DictCursor)


@pytest.fixture()
def db():
    ejecutar_script(RAIZ / "database" / "barberhub.sql")
    c = conectar()
    yield c
    c.close()


def reservar(c, cliente, servicio, barbero, hora, fecha=DIA, origen="APP", creador=None):
    with c.cursor() as cur:
        cur.execute("CALL sp_crear_reserva(%s,%s,%s,%s,%s,%s,%s,NULL,%s)",
                    (cliente, servicio, barbero, fecha, hora, origen, creador or cliente, AHORA))
        return cur.fetchone()


def error_de(fn):
    with pytest.raises(pymysql.err.OperationalError) as e:
        fn()
    return e.value.args[1].split(":")[0]


def franjas(c, servicio, barbero, fecha=DIA):
    with c.cursor() as cur:
        cur.execute("CALL sp_disponibilidad(%s,%s,%s,%s)", (servicio, barbero, fecha, AHORA))
        return {str(f["hora_inicio"])[:-3].zfill(5): f["estado"] for f in cur.fetchall()}


# Caso 1 ------------------------------------------------------------------
def test_caso1_dos_barberos_misma_hora_se_aceptan(db):
    r1 = reservar(db, ALEX, CORTE, CARLOS, "11:00")
    r2 = reservar(db, IVAN, CORTE, RUBEN, "11:00")
    assert r1["id_barbero"] == CARLOS and r2["id_barbero"] == RUBEN
    assert r1["hora_inicio"] == r2["hora_inicio"]


# Caso 2 ------------------------------------------------------------------
def test_caso2_mismo_barbero_solape_parcial_se_rechaza(db):
    reservar(db, ALEX, CORTE, CARLOS, "11:00")                 # 11:00-11:30
    # 11:15 no es inicio de franja (intervalo 30): primero lo para HORA_NO_VALIDA.
    assert error_de(lambda: reservar(db, IVAN, CORTE, CARLOS, "11:15")) == "HORA_NO_VALIDA"
    # Solape real con una reserva más larga que empieza antes: 10:30-11:15 (Fade)
    assert error_de(lambda: reservar(db, IVAN, FADE, CARLOS, "10:30")) == "FRANJA_OCUPADA"
    # Reserva que empieza antes y termina después de la existente: 10:30-11:30
    assert error_de(lambda: reservar(db, IVAN, CORTE_BARBA, CARLOS, "10:30")) == "FRANJA_OCUPADA"


def test_caso2b_trigger_impide_solape_aunque_se_salte_el_procedimiento(db):
    reservar(db, ALEX, CORTE, CARLOS, "11:00")
    with db.cursor() as cur, pytest.raises(pymysql.err.OperationalError) as e:
        cur.execute("""INSERT INTO reserva (id_barberia,id_barbero,id_cliente,id_servicio,fecha,
                       hora_inicio,hora_fin,precio,origen,id_creador)
                       VALUES (1,%s,%s,1,%s,'11:15','11:45',15,'APP',%s)""",
                    (CARLOS, IVAN, DIA, IVAN))
    assert "FRANJA_OCUPADA" in e.value.args[1]


# Caso 3 ------------------------------------------------------------------
def test_caso3_horarios_consecutivos_se_aceptan(db):
    reservar(db, ALEX, CORTE, CARLOS, "11:00")                 # 11:00-11:30
    r = reservar(db, IVAN, CORTE, CARLOS, "11:30")             # 11:30-12:00
    assert str(r["hora_inicio"]) == "11:30:00"


# Caso 4 ------------------------------------------------------------------
def test_caso4_cancelar_libera_la_franja(db):
    r = reservar(db, ALEX, CORTE, CARLOS, "11:00")
    assert franjas(db, CORTE, CARLOS)["11:00"] == "OCUPADA"
    with db.cursor() as cur:
        cur.execute("CALL sp_cancelar_reserva(%s,%s,%s)", (r["id_reserva"], ALEX, AHORA))
    assert franjas(db, CORTE, CARLOS)["11:00"] == "LIBRE"
    reservar(db, IVAN, CORTE, CARLOS, "11:00")


# Caso 5 ------------------------------------------------------------------
def test_caso5_barbero_inactivo_se_rechaza(db):
    assert error_de(lambda: reservar(db, ALEX, CORTE, SERGI, "11:00")) == "BARBERO_INACTIVO"
    assert error_de(lambda: franjas(db, CORTE, SERGI)) == "BARBERO_INACTIVO"


# Caso 6 ------------------------------------------------------------------
def test_caso6_fuera_de_jornada_se_rechaza(db):
    # Mateo solo trabaja por la tarde entre semana (14:00-20:00)
    assert error_de(lambda: reservar(db, ALEX, CORTE, MATEO, "11:00")) == "FUERA_DE_HORARIO"
    # Corte + barba (60 min) a las 19:30 acabaría a las 20:30
    assert error_de(lambda: reservar(db, ALEX, CORTE_BARBA, CARLOS, "19:30")) == "FUERA_DE_HORARIO"
    # Rubén libra los lunes (18/01/2027)
    assert error_de(lambda: reservar(db, ALEX, CORTE, RUBEN, "11:00", fecha="2027-01-18")) \
        == "BARBERO_NO_DISPONIBLE"
    # Domingo cerrado y festivo
    assert error_de(lambda: reservar(db, ALEX, CORTE, CARLOS, "11:00", fecha="2027-01-17")) == "DIA_CERRADO"
    with db.cursor() as cur:
        cur.execute("INSERT INTO dia_especial (id_barberia,fecha,cerrado,descripcion) "
                    "VALUES (1,'2027-01-25',TRUE,'Festivo local')")
    assert error_de(lambda: reservar(db, ALEX, CORTE, CARLOS, "11:00", fecha="2027-01-25")) == "DIA_CERRADO"
    assert franjas(db, CORTE, CARLOS, fecha="2027-01-25") == {}
    # Fecha pasada
    assert error_de(lambda: reservar(db, ALEX, CORTE, CARLOS, "11:00", fecha="2027-01-13")) == "FECHA_PASADA"
    # La disponibilidad de Mateo solo ofrece la tarde
    horas = franjas(db, CORTE, MATEO)
    assert min(horas) == "14:00" and max(horas) == "19:30"


def test_caso6b_vacaciones_y_dia_especial(db):
    with db.cursor() as cur:
        cur.execute("INSERT INTO ausencia_barbero (id_barbero,fecha_inicio,fecha_fin,motivo) "
                    "VALUES (%s,'2027-01-20','2027-01-22','Curso')", (CARLOS,))
        cur.execute("INSERT INTO dia_especial (id_barberia,fecha,cerrado,hora_apertura,hora_cierre,descripcion) "
                    "VALUES (1,'2027-01-19',FALSE,'10:00','14:00','Inventario')")
    assert error_de(lambda: reservar(db, ALEX, CORTE, CARLOS, "11:00", fecha="2027-01-21")) \
        == "BARBERO_NO_DISPONIBLE"
    assert error_de(lambda: reservar(db, ALEX, CORTE, CARLOS, "16:00", fecha="2027-01-19")) \
        == "FUERA_DE_HORARIO"
    reservar(db, ALEX, CORTE, CARLOS, "13:30", fecha="2027-01-19")


# Caso 7 ------------------------------------------------------------------
def carrera(llamadas):
    """Lanza las llamadas a la vez (una conexión por hilo) y devuelve los resultados."""
    barrera = threading.Barrier(len(llamadas))
    resultados = [None] * len(llamadas)

    def hilo(i, sql, args):
        c = conectar()
        try:
            barrera.wait()
            with c.cursor() as cur:
                cur.execute(sql, args)
            resultados[i] = "OK"
        except pymysql.err.OperationalError as e:
            resultados[i] = e.args[1].split(":")[0]
        finally:
            c.close()

    hilos = [threading.Thread(target=hilo, args=(i, *ll)) for i, ll in enumerate(llamadas)]
    [h.start() for h in hilos]
    [h.join() for h in hilos]
    return resultados


SQL_RESERVA = "CALL sp_crear_reserva(%s,%s,%s,%s,%s,'APP',%s,NULL,%s)"


@pytest.mark.parametrize("ronda", range(10))
def test_caso7_doble_reserva_simultanea_mismo_barbero(db, ronda):
    # Tres peticiones que se solapan entre sí: misma hora exacta (11:00) y una
    # que empieza antes y termina después (Corte + barba 10:30-11:30).
    res = carrera([(SQL_RESERVA, (ALEX, FADE, CARLOS, DIA, "11:00", ALEX, AHORA)),
                   (SQL_RESERVA, (IVAN, CORTE, CARLOS, DIA, "11:00", IVAN, AHORA)),
                   (SQL_RESERVA, (JORDI, CORTE_BARBA, CARLOS, DIA, "10:30", JORDI, AHORA))])
    assert res.count("OK") == 1, res
    assert all(r in ("OK", "FRANJA_OCUPADA") for r in res), res
    with db.cursor() as cur:
        cur.execute("SELECT COUNT(*) n FROM reserva WHERE fecha=%s AND estado<>'CANCELADA'", (DIA,))
        assert cur.fetchone()["n"] == 1


def test_caso7b_simultaneas_con_barberos_distintos_no_se_bloquean(db):
    res = carrera([(SQL_RESERVA, (ALEX, CORTE, CARLOS, DIA, "11:00", ALEX, AHORA)),
                   (SQL_RESERVA, (IVAN, CORTE, RUBEN, DIA, "11:00", IVAN, AHORA))])
    assert res == ["OK", "OK"]


def test_mismo_cliente_no_puede_estar_en_dos_sillas(db):
    reservar(db, ALEX, CORTE, CARLOS, "11:00")
    assert error_de(lambda: reservar(db, ALEX, CORTE, RUBEN, "11:00")) == "CLIENTE_OCUPADO"


def test_reasignar_a_otro_barbero_conserva_codigo(db):
    r = reservar(db, LAIA, CORTE, CARLOS, "11:00", origen="TELEFONO", creador=LAURA)
    reservar(db, ALEX, CORTE, RUBEN, "12:00")
    with db.cursor() as cur:
        cur.execute("CALL sp_reasignar_reserva(%s,%s,%s,%s,%s,%s)",
                    (r["id_reserva"], RUBEN, DIA, "11:30", LAURA, AHORA))
        nueva = cur.fetchone()
    assert nueva["codigo"] == r["codigo"] and nueva["id_barbero"] == RUBEN
    assert str(nueva["hora_fin"]) == "12:00:00"
    with db.cursor() as cur:
        with pytest.raises(pymysql.err.OperationalError) as e:
            cur.execute("CALL sp_reasignar_reserva(%s,%s,%s,%s,%s,%s)",
                        (r["id_reserva"], RUBEN, DIA, "12:00", LAURA, AHORA))
    assert "FRANJA_OCUPADA" in e.value.args[1]


def test_recepcion_crea_reserva_y_bloquea_franja_en_la_app(db):
    reservar(db, 4, CORTE_BARBA, RUBEN, "18:00", origen="TELEFONO", creador=LAURA)
    f = franjas(db, CORTE, RUBEN)
    assert f["18:00"] == "OCUPADA" and f["18:30"] == "OCUPADA"
    # Otros barberos siguen libres a esa hora
    assert franjas(db, CORTE, CARLOS)["18:00"] == "LIBRE"


# Migración ---------------------------------------------------------------
def test_migracion_desde_sprint02_conserva_datos():
    ejecutar_script(RAIZ / "database" / "sprint02" / "barberhub.sql")
    c = conectar()
    with c.cursor() as cur:
        cur.execute("SELECT COUNT(*) n FROM reserva"); antes = cur.fetchone()["n"]
        cur.execute("SELECT COUNT(*) n FROM usuario"); usuarios = cur.fetchone()["n"]
        cur.execute("SELECT COUNT(*) n FROM servicio"); servicios = cur.fetchone()["n"]
        cur.execute("SELECT GROUP_CONCAT(codigo ORDER BY id_reserva) c FROM reserva"); codigos = cur.fetchone()["c"]
    c.close()
    ejecutar_script(RAIZ / "database" / "migracion_sprint02_a_sprint03.sql")
    c = conectar()
    with c.cursor() as cur:
        cur.execute("SELECT COUNT(*) n, SUM(id_barbero=1) en_carlos FROM reserva"); r = cur.fetchone()
        assert r["n"] == antes and r["en_carlos"] == antes
        cur.execute("SELECT COUNT(*) n FROM usuario"); assert cur.fetchone()["n"] == usuarios
        cur.execute("SELECT COUNT(*) n FROM servicio"); assert cur.fetchone()["n"] == servicios
        cur.execute("SELECT GROUP_CONCAT(codigo ORDER BY id_reserva) c FROM reserva")
        assert cur.fetchone()["c"] == codigos
        cur.execute("SELECT COUNT(*) n FROM barbero"); assert cur.fetchone()["n"] == 4
    # Tras migrar, la regla multi-barbero funciona
    r1 = reservar(c, ALEX, CORTE, CARLOS, "11:00")
    r2 = reservar(c, IVAN, CORTE, RUBEN, "11:00")
    assert r1 and r2
    assert error_de(lambda: reservar(c, JORDI, CORTE, CARLOS, "11:00")) == "FRANJA_OCUPADA"
    # Volver a ejecutar la migración se detiene sin tocar nada
    with pytest.raises(subprocess.CalledProcessError):
        subprocess.run(["mariadb", "-u", USUARIO, f"-p{CLAVE}"],
                       stdin=open(RAIZ / "database" / "migracion_sprint02_a_sprint03.sql", "rb"),
                       check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    c.close()
