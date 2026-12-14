"""Genera barberhub.sql y migracion_sprint02_a_sprint03.sql a partir de src/.
Así los procedimientos y las tablas nuevas son idénticos en los dos scripts."""
import re, pathlib
d = pathlib.Path(__file__).parent
src = lambda n: (d / 'src' / n).read_text(encoding='utf-8')
tablas = src('10_tablas.sql')

def bloque_tabla(nombre):
    """Comentario + CREATE TABLE + CREATE INDEX de una tabla de 10_tablas.sql."""
    m = re.search(r'((?:--[^\n]*\n)*)CREATE TABLE ' + nombre + r' \(.*?\) ENGINE = InnoDB;\n'
                  r'(?:\s*CREATE INDEX [^\n]* ON ' + nombre + r' [^\n]*\n)*', tablas, re.S)
    return m.group(0)

instalacion = (src('05_cabecera_instalacion.sql') + '\n' + tablas + '\n' + src('20_logica.sql') + '\n'
               + src('30_datos_base.sql') + '\n' + src('31_barberos.sql') + '\n' + src('32_reservas.sql')
               + src('90_final_instalacion.sql'))
nuevas = '\n'.join(bloque_tabla(t) for t in ('dia_especial', 'barbero', 'horario_barbero', 'ausencia_barbero'))
migracion = (src('05_cabecera_migracion.sql') + '\n' + nuevas
             + '\n-- ---------------------------------------------------------------------\n'
               '-- 2. BARBEROS FICTICIOS, JORNADAS, AUSENCIAS Y FESTIVOS\n'
               '-- ---------------------------------------------------------------------\n'
             + src('31_barberos.sql') + src('40_migracion_reserva.sql') + '\n'
             + '-- ---------------------------------------------------------------------\n'
               '-- 4. LÓGICA (vista, procedimientos y triggers multi-barbero)\n'
             + src('20_logica.sql') + src('95_comprobaciones_migracion.sql'))
(d / 'barberhub.sql').write_text(instalacion, encoding='utf-8')
(d / 'migracion_sprint02_a_sprint03.sql').write_text(migracion, encoding='utf-8')
print('OK', len(instalacion.splitlines()), len(migracion.splitlines()))
