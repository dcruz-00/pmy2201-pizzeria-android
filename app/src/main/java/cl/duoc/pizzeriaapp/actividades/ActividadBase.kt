package cl.duoc.pizzeriaapp.actividades

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import cl.duoc.pizzeriaapp.PizzeriaApplication
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Base común de las Activities (semana 8). Cada Activity solo crea su ViewModel y muestra su
// pantalla; esto evita repetir en todas el acceso a los datos y el tema.
// Todas usan el mismo ContenedorDatos (vive en PizzeriaApplication), así un pedido registrado
// en PedidosActivity aparece en el resumen de MainActivity al volver.
abstract class ActividadBase : ComponentActivity() {

    protected val datos: ContenedorDatos get() = (application as PizzeriaApplication).datos

    // Flecha "volver" de la barra. Si la pantalla se abrió desde fuera de la app (un enlace o una
    // notificación sin la principal debajo), primero abre la principal para no salir de la app.
    protected fun volver() {
        if (isTaskRoot && this !is MainActivity) startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    // Se llama desde onCreate, después de super.onCreate.
    protected fun mostrar(contenido: @Composable () -> Unit) {
        enableEdgeToEdge()
        setContent { PizzeriaAppTheme(content = contenido) }
    }
}
