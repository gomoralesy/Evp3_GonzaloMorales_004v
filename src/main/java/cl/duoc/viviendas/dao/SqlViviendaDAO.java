package cl.duoc.viviendas.dao;

import cl.duoc.viviendas.conexion.ConexionBD;
import cl.duoc.viviendas.model.Casa;
import cl.duoc.viviendas.model.Departamento;
import cl.duoc.viviendas.model.Vivienda;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class SqlViviendaDAO implements ViviendaDAO {
        private static final String SQL_OBTENER_TODOS = """
                SELECT v.id, tv.descripcion AS tipo, v.codigo, v.superficie,
                       v.habitaciones, v.piso, v.gasto_comun_al_dia,
                       v.estacionamiento, v.patio
                FROM vivienda v
                JOIN tipo_vivienda tv ON tv.id_tipo = v.id_tipo
                ORDER BY v.id
                """;
        private static final String SQL_INSERTAR = """
                INSERT INTO vivienda
                    (id_tipo, codigo, superficie, habitaciones, piso,
                    gasto_comun_al_dia, estacionamiento, patio)
                VALUES (?,?,?,?,?,?,?,?)
                """;
        private static final String SQL_ACTUALIZAR = """
                UPDATE vivienda
                    SET id_tipo=?git init,codigo=?, superficie=?, habitaciones=?,
                    piso=?, gasto_comun_al_dia=?, estacionamiento=?, patio=?
                WHERE id = ?
                """;
        private static final String SQL_ELIMINAR = """
                DELETE FROM vivienda
                WHERE id = ?
                """;

    @Override
    public List<Vivienda> obtenerTodos() throws PersistenciaException {
        List<Vivienda> viviendas = new ArrayList<>();

        try (Connection conexion = ConexionBD.getConnection();
             PreparedStatement sentencia = conexion.prepareStatement(SQL_OBTENER_TODOS);
             ResultSet resultado = sentencia.executeQuery()) {

            while (resultado.next()){
                int id = resultado.getInt("id");
                String tipo = resultado.getString("tipo");
                String codigo = resultado.getString("codigo");
                double superficie = resultado.getDouble("superficie");
                int habitaciones = resultado.getInt("habitaciones");

                Vivienda vivienda;
                if (Departamento.TIPO.equals(tipo)) {
                    vivienda = new Departamento(
                            codigo,superficie,habitaciones,resultado.getInt("piso"),
                            resultado.getInt("gasto_comun_al_dia")==1,
                            resultado.getInt("estacionamiento")==1
                    );
                } else if (Casa.TIPO.equals(tipo)) {
                    vivienda = new Casa(
                            codigo,superficie,habitaciones,resultado.getInt("patio")==1
                    );
                } else  {
                    throw new SQLException("Tipo de vivienda desconocida: "+tipo);
                }
                vivienda.setId(id);
                viviendas.add(vivienda);
            }
            return viviendas;
        } catch (SQLException | IllegalArgumentException e) {
            throw new PersistenciaException("No fue posible obtener las viviendas.", e);
        }
    }

    @Override
    public void insertar(Vivienda vivienda) throws PersistenciaException {
        validarVivienda(vivienda,"insertar");

        try (Connection conexion = ConexionBD.getConnection();
            PreparedStatement sentencia = conexion.prepareStatement(SQL_INSERTAR, new String[]{"ID"})){

            completarDatos(sentencia, vivienda);
            sentencia.executeUpdate();

            try (ResultSet claves = sentencia.getGeneratedKeys()){
                if (claves.next()) {
                    vivienda.setId(claves.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("No se pudo insertar la vivienda.", e);
        }
    }

    @Override
    public void actualizar(Vivienda vivienda) throws PersistenciaException {
        validarVivienda(vivienda,"actualizar");
        if (vivienda.getId()<=0) {
            throw new PersistenciaException("No se pudo actualizar la vivienda, ID invalido.");
        }

        try (Connection conexion = ConexionBD.getConnection();
            PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTUALIZAR)){

            completarDatos(sentencia, vivienda);
            sentencia.setInt(9,vivienda.getId());
            int filas = sentencia.executeUpdate();
            if (filas==0) {
                throw new PersistenciaException("No se pudo actualizar la vivienda con ID "
                        +vivienda.getId()+".");
            }
        } catch (SQLException e){
            throw new PersistenciaException("No se pudo actualizar la vivienda.", e);
        }
    }

    @Override
    public void eliminar(int id) throws PersistenciaException {
        if  (id <= 0) {
            throw new PersistenciaException("No fue posible eliminar: ID invalido.");
        }

        try (Connection conexion = ConexionBD.getConnection();
            PreparedStatement sentencia = conexion.prepareStatement(SQL_ELIMINAR)){

            sentencia.setInt(1,id);
            int filas = sentencia.executeUpdate();
            if (filas==0) {
                throw new PersistenciaException("No se pudo eliminar la vivienda con ID "+id+".");
            }
        }catch (SQLException e){
            throw   new PersistenciaException("No se pudo eliminar la vivienda.", e);
        }
    }

    private void completarDatos(PreparedStatement sentencia, Vivienda vivienda) throws SQLException{
        sentencia.setInt(1, Departamento.TIPO.equals(vivienda.getTipo()) ? 1 : 2);
        sentencia.setString(2, vivienda.getCodigo());
        sentencia.setDouble(3, vivienda.getSuperficie());
        sentencia.setInt(4, vivienda.getHabitaciones());

        if (vivienda instanceof Departamento departamento){
            sentencia.setInt(5, departamento.getPiso());
            sentencia.setInt(6, departamento.isGastoComunAlDia() ? 1 : 0);
            sentencia.setInt(7, departamento.isEstacionamiento() ? 1 : 0);
            sentencia.setNull(8, Types.NUMERIC);
        } else if (vivienda instanceof Casa casa) {
            sentencia.setNull(5, Types.NUMERIC);
            sentencia.setNull(6, Types.NUMERIC);
            sentencia.setNull(7, Types.NUMERIC);
            sentencia.setInt(8, casa.isPatio() ? 1 : 0);
        } else {
            throw new SQLException("Tipo de vivienda no soportado.");
        }
    }

    private void validarVivienda(Vivienda vivienda, String operacion) throws PersistenciaException {
        if (vivienda == null){
            throw new PersistenciaException("No fue posible "+operacion+": La vivienda no puede ser nula");
        }
        if (!(vivienda instanceof Departamento) && !(vivienda instanceof Casa)){
            throw new PersistenciaException("No fue posible "+operacion+": tipo de vivendo no soportado "+vivienda);
        }
    }
}
