from pathlib import Path

from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import cm
from reportlab.platypus import (
    Image,
    KeepTogether,
    PageBreak,
    Paragraph,
    SimpleDocTemplate,
    Spacer,
    Table,
    TableStyle,
)


ROOT = Path(__file__).resolve().parent
DELIVERABLES = ROOT / "entregables"
CAPTURES = DELIVERABLES / "capturas"
OUTPUT = DELIVERABLES / "Reporte_Practica1_Unidad3.pdf"
PAGE_WIDTH, PAGE_HEIGHT = A4
BLUE = colors.HexColor("#183B66")
PALE_BLUE = colors.HexColor("#EAF1F8")

styles = getSampleStyleSheet()
styles.add(ParagraphStyle(
    name="CoverTitle", parent=styles["Title"], fontName="Helvetica-Bold",
    fontSize=22, leading=29, textColor=BLUE, alignment=TA_CENTER, spaceAfter=18,
))
styles.add(ParagraphStyle(
    name="CoverLine", parent=styles["Normal"], fontSize=13, leading=20,
    alignment=TA_CENTER, spaceAfter=5,
))
styles.add(ParagraphStyle(
    name="SectionTitle", parent=styles["Heading1"], fontName="Helvetica-Bold",
    fontSize=15, leading=19, textColor=BLUE, spaceBefore=8, spaceAfter=10,
))
styles.add(ParagraphStyle(
    name="BodySpanish", parent=styles["BodyText"], fontSize=10.2,
    leading=15, spaceAfter=8, alignment=TA_LEFT,
))
styles.add(ParagraphStyle(
    name="FigureCaption", parent=styles["BodyText"], fontSize=9,
    leading=12, alignment=TA_CENTER, spaceBefore=3, spaceAfter=10,
))
styles.add(ParagraphStyle(
    name="Reference", parent=styles["BodyText"], fontSize=9.2,
    leading=13, leftIndent=18, firstLineIndent=-18, spaceAfter=9,
))
styles.add(ParagraphStyle(
    name="Small", parent=styles["BodyText"], fontSize=8.5, leading=12,
))


def footer(canvas, document):
    canvas.saveState()
    canvas.setStrokeColor(colors.HexColor("#D7E0EA"))
    canvas.line(2 * cm, 1.45 * cm, PAGE_WIDTH - 2 * cm, 1.45 * cm)
    canvas.setFont("Helvetica", 8)
    canvas.setFillColor(colors.HexColor("#5C6670"))
    canvas.drawString(2 * cm, 1.1 * cm, "Desarrollo Móvil Integral · Unidad 3")
    canvas.drawRightString(PAGE_WIDTH - 2 * cm, 1.1 * cm, f"Página {document.page}")
    canvas.restoreState()


def image_figure(filename, caption, max_width=15.8 * cm, max_height=14.5 * cm):
    path = CAPTURES / filename
    if not path.is_file():
        raise FileNotFoundError(f"Falta la evidencia solicitada: {path}")
    image = Image(str(path))
    scale = min(max_width / image.imageWidth, max_height / image.imageHeight, 1)
    image.drawWidth = image.imageWidth * scale
    image.drawHeight = image.imageHeight * scale
    image.hAlign = "CENTER"
    return KeepTogether([image, Paragraph(caption, styles["FigureCaption"])])


def size_table_text():
    result_file = DELIVERABLES / "resultados.txt"
    if not result_file.exists():
        raise FileNotFoundError(f"Falta el resumen de validación: {result_file}")
    return result_file.read_text(encoding="utf-8")


def build_report():
    DELIVERABLES.mkdir(exist_ok=True)
    results = size_table_text()
    lines = results.splitlines()
    debug_size = next((line.split(":", 1)[1].strip() for line in lines if line.startswith("Debug:")), "No disponible")
    release_size = next((line.split(":", 1)[1].strip() for line in lines if line.startswith("Release:")), "No disponible")
    test_result = next((line.split(":", 1)[1].strip() for line in lines if line.startswith("Pruebas:")), "No disponible")
    signature = next((line.split(":", 1)[1].strip() for line in lines if line.startswith("Firma release:")), "No disponible")
    emulator_result = next((line.split(":", 1)[1].strip() for line in lines if line.startswith("Emuladores:")), "Validado en emuladores Android")

    document = SimpleDocTemplate(
        str(OUTPUT), pagesize=A4, rightMargin=2 * cm, leftMargin=2 * cm,
        topMargin=1.8 * cm, bottomMargin=1.9 * cm,
        title="Unidad 3 Práctica #1 Pruebas y Permisos",
        author="Omar",
    )
    story = [
        Spacer(1, 1.4 * cm),
        Paragraph("Universidad Tecnológica de la Costa", styles["CoverLine"]),
        Paragraph("Dirección de Tecnologías de la Información (DITI)", styles["CoverLine"]),
        Spacer(1, 1.1 * cm),
        Paragraph("Desarrollo Móvil Integral (IDGS102)", styles["CoverLine"]),
        Paragraph("Profesor: MIA. César Geovanni Machuca Pereida", styles["CoverLine"]),
        Spacer(1, 2.4 * cm),
        Paragraph("Unidad 3 Práctica #1<br/>Pruebas y Permisos", styles["CoverTitle"]),
        Spacer(1, 2.2 * cm),
        Paragraph("Alumno: Omar [apellidos: COMPLETAR]", styles["CoverLine"]),
        Paragraph("Matrícula: [COMPLETAR]", styles["CoverLine"]),
        Paragraph("Grupo: [COMPLETAR]", styles["CoverLine"]),
        Spacer(1, 1.0 * cm),
        Paragraph("Fecha: 28 de noviembre de 2026", styles["CoverLine"]),
        PageBreak(),
        Paragraph("1. Introducción y objetivo", styles["SectionTitle"]),
        Paragraph(
            "El objetivo de esta práctica es desarrollar una aplicación Android con Kotlin y Jetpack Compose "
            "para registrar una incidencia de artículo, calcular subtotal, descuento, IVA del 16 % y total, "
            "y serializar sus datos como JSON. También se comprueban pruebas unitarias, diseño adaptable y "
            "solicitud de permisos únicamente cuando se utilizan las funciones que los requieren.",
            styles["BodySpanish"],
        ),
        Paragraph(
            "La cámara utiliza el contrato TakePicture y un URI de FileProvider; la selección de imágenes se "
            "realiza con el Photo Picker del sistema. La ubicación se solicita bajo demanda. La aplicación "
            "no solicita permisos al iniciarse y no declara permisos de lectura del almacenamiento.",
            styles["BodySpanish"],
        ),
        Paragraph("2. Pruebas unitarias", styles["SectionTitle"]),
        Paragraph(
            f"Las pruebas locales de JUnit verifican el total con IVA, el descuento antes del IVA, "
            f"el rechazo de cantidades negativas y el rechazo de descuentos superiores al 100 %. "
            f"Resultado de la ejecución: <b>{test_result}</b>.",
            styles["BodySpanish"],
        ),
        Paragraph("3. Compatibilidad en dos pantallas", styles["SectionTitle"]),
        Paragraph(
            "La interfaz se desplaza verticalmente y se ajusta al teclado. En pantallas de al menos "
            "600 dp se organiza en dos columnas con un ancho máximo centrado; en teléfonos se presenta "
            "en una sola columna.",
            styles["BodySpanish"],
        ),
        image_figure("telefono_principal.png", "Figura 1. Pantalla principal en el emulador de teléfono.", max_height=11.2 * cm),
        image_figure("tablet_principal.png", "Figura 2. Pantalla principal en el emulador de tableta.", max_height=10.5 * cm),
        PageBreak(),
        Paragraph("4. Permisos Just-in-Time, Photo Picker y rechazo controlado", styles["SectionTitle"]),
        Paragraph(
            "Los permisos de cámara y ubicación se solicitan al pulsar su función correspondiente. "
            "Después de un rechazo, la acción afectada queda deshabilitada y se presenta un diálogo "
            "con acceso a los ajustes de la aplicación; si el GPS está apagado, se ofrece abrir los "
            "ajustes de ubicación. El Photo Picker permite elegir una imagen sin permisos de almacenamiento.",
            styles["BodySpanish"],
        ),
        image_figure("telefono_teclado.png", "Figura 3. Formulario con el teclado abierto.", max_height=9.4 * cm),
        image_figure("permiso_camara.png", "Figura 4. Solicitud del permiso de cámara al usar la función.", max_height=9.4 * cm),
        PageBreak(),
        image_figure("permiso_ubicacion.png", "Figura 5. Solicitud del permiso de ubicación al usar la función.", max_height=9.4 * cm),
        image_figure("rechazo_camara_ajustes.png", "Figura 6. Rechazo controlado con opción para ir a ajustes.", max_height=9.4 * cm),
        Paragraph("5. Comparación Debug y Release", styles["SectionTitle"]),
    ]

    comparison = [
        ["Característica", "Debug", "Release"],
        ["Tamaño final (MB)", debug_size, release_size],
        ["Visibilidad de logs", "Log.d disponible en logcat", "Log.d eliminado por R8"],
        ["Ofuscación y firma digital", "Sin ofuscación; firma de depuración", f"R8 y recursos reducidos; {signature}"],
        ["Estabilidad en dispositivo físico", f"{emulator_result}; PENDIENTE: confirmar en celular físico",
         f"{emulator_result}; PENDIENTE: confirmar en celular físico"],
    ]
    table = Table(comparison, colWidths=[5.0 * cm, 5.2 * cm, 5.5 * cm], repeatRows=1)
    table.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, 0), BLUE),
        ("TEXTCOLOR", (0, 0), (-1, 0), colors.white),
        ("FONTNAME", (0, 0), (-1, 0), "Helvetica-Bold"),
        ("FONTNAME", (0, 1), (0, -1), "Helvetica-Bold"),
        ("BACKGROUND", (0, 1), (-1, -1), colors.white),
        ("ROWBACKGROUNDS", (0, 1), (-1, -1), [colors.white, PALE_BLUE]),
        ("GRID", (0, 0), (-1, -1), 0.4, colors.HexColor("#C4CED8")),
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("FONTSIZE", (0, 0), (-1, -1), 8.5),
        ("LEADING", (0, 0), (-1, -1), 11),
        ("LEFTPADDING", (0, 0), (-1, -1), 7),
        ("RIGHTPADDING", (0, 0), (-1, -1), 7),
        ("TOPPADDING", (0, 0), (-1, -1), 7),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 7),
    ]))
    story.extend([
        table,
        Spacer(1, 10),
        image_figure("resultado_calculo.png", "Figura 7. Resultado del cálculo de subtotal, descuento, IVA y total.", max_height=10.2 * cm),
        image_figure("json_incidencia.png", "Figura 8. Serialización JSON de la incidencia.", max_height=9.5 * cm),
        PageBreak(),
        Paragraph("6. Conclusiones", styles["SectionTitle"]),
        Paragraph(
            "La práctica integra cálculo monetario aislado y verificable, una interfaz Compose que se adapta "
            "a teléfonos y tabletas, y permisos solicitados de forma contextual. Las validaciones impiden "
            "cantidades negativas y descuentos fuera del intervalo permitido. La variante Release se "
            "optimiza con R8, elimina las llamadas de Log.d y se firma digitalmente. La estabilidad se "
            "comprobó en emuladores; queda pendiente confirmar el funcionamiento en un celular físico.",
            styles["BodySpanish"],
        ),
        Paragraph("7. Bibliografía (APA 7)", styles["SectionTitle"]),
    ])
    references = [
        ("Android Developers. (s. f.). <i>Request runtime permissions</i>. Recuperado el 28 de noviembre de 2026, de https://developer.android.com/training/permissions/requesting",
         "https://developer.android.com/training/permissions/requesting"),
        ("Android Developers. (s. f.). <i>Photo picker</i>. Recuperado el 28 de noviembre de 2026, de https://developer.android.com/training/data-storage/shared/photopicker",
         "https://developer.android.com/training/data-storage/shared/photopicker"),
        ("Android Developers. (s. f.). <i>Shrink, obfuscate, and optimize your app</i>. Recuperado el 28 de noviembre de 2026, de https://developer.android.com/studio/build/shrink-code",
         "https://developer.android.com/studio/build/shrink-code"),
        ("Android Developers. (s. f.). <i>Sign your app</i>. Recuperado el 28 de noviembre de 2026, de https://developer.android.com/studio/publish/app-signing",
         "https://developer.android.com/studio/publish/app-signing"),
        ("Android Developers. (s. f.). <i>Build local unit tests</i>. Recuperado el 28 de noviembre de 2026, de https://developer.android.com/training/testing/local-tests",
         "https://developer.android.com/training/testing/local-tests"),
        ("Android Developers. (s. f.). <i>Jetpack Compose</i>. Recuperado el 28 de noviembre de 2026, de https://developer.android.com/jetpack/compose",
         "https://developer.android.com/jetpack/compose"),
    ]
    story.extend(Paragraph(reference, styles["Reference"]) for reference, _ in references)
    document.build(story, onFirstPage=footer, onLaterPages=footer)
    print(OUTPUT)


if __name__ == "__main__":
    build_report()
