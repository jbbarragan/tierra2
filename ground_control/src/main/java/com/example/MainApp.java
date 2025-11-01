package com.example;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.geotools.data.DataStore;
import org.geotools.data.DataStoreFinder;
import org.geotools.data.FeatureSource;
import org.geotools.data.simple.SimpleFeatureCollection;
import org.geotools.geojson.feature.FeatureJSON;
import org.opengis.feature.simple.SimpleFeature;
import org.opengis.feature.simple.SimpleFeatureType;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.Scene;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.text.Font;
import javafx.scene.transform.Rotate;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import javafx.util.Duration;

public class MainApp extends Application {

    private XYChart.Series<Number, Number> series;
    private int xCounter = 0;
    private TextArea terminal;

    private Rotate rotateX;
    private Rotate rotateY;
    private Rotate rotateZ;

    @Override
    public void start(Stage stage) {
        stage.setTitle("Ground Control - Interface");

        // Terminal
        terminal = new TextArea();
        terminal.setEditable(false);
        terminal.setFont(Font.font("Monospaced", 12));
        terminal.setStyle("-fx-control-inner-background: black; -fx-text-fill: #00FF00;");
        terminal.setWrapText(true);
        terminal.appendText("[INFO] Ground Control started\n");

        GridPane grid = new GridPane();
        grid.setPadding(new Insets(4));
        grid.setHgap(4);
        grid.setVgap(4);

        // 2x2 Grid
        ColumnConstraints col1 = new ColumnConstraints();
        ColumnConstraints col2 = new ColumnConstraints();
        col1.setPercentWidth(50);
        col2.setPercentWidth(50);
        col1.setHgrow(Priority.ALWAYS);
        col2.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(col1, col2);

        RowConstraints row1 = new RowConstraints();
        RowConstraints row2 = new RowConstraints();
        row1.setPercentHeight(50);
        row2.setPercentHeight(50);
        row1.setVgrow(Priority.ALWAYS);
        row2.setVgrow(Priority.ALWAYS);
        grid.getRowConstraints().addAll(row1, row2);

        // Top-left: Map
        WebView mapView = new WebView();
        GridPane.setHgrow(mapView, Priority.ALWAYS);
        GridPane.setVgrow(mapView, Priority.ALWAYS);
        grid.add(mapView, 0, 0);

        // Top-right: Terminal
        grid.add(terminal, 1, 0);
        GridPane.setHgrow(terminal, Priority.ALWAYS);
        GridPane.setVgrow(terminal, Priority.ALWAYS);

        // Bottom-left: 3D model viewer
        Group modelRoot = new Group();
        SubScene modelScene = new SubScene(modelRoot, 400, 300, true, SceneAntialiasing.BALANCED);
        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setTranslateZ(-600);
        camera.setNearClip(0.1);
        camera.setFarClip(2000);
        modelScene.setCamera(camera);
        modelScene.setFill(Color.gray(0.15));

        // Carga OBJ o STL
        try (InputStream objStream = getResourceAsStream("/rocket.obj")) {
            if (objStream != null) {
                MeshView mesh = ObjLoader.loadMeshViewFromOBJ(objStream);
                setupMesh(mesh, modelRoot);
                terminal.appendText("[INFO] rocket.obj cargado correctamente.\n");
            } else {
                try (InputStream stlStream = getResourceAsStream("/rocket.stl")) {
                    if (stlStream != null) {
                        MeshView mesh = StlLoader.loadMeshViewFromSTL(stlStream);
                        setupMesh(mesh, modelRoot);
                        terminal.appendText("[INFO] rocket.stl cargado correctamente.\n");
                    } else {
                        terminal.appendText("[WARN] No se encontró rocket.obj ni rocket.stl en recursos.\n");
                    }
                }
            }
        } catch (Exception e) {
            terminal.appendText("[ERROR] Falló carga de modelo: " + e.getMessage() + "\n");
        }

        // Slider para mover modelo
        Slider moveSlider = new Slider(-200, 200, 0);
        moveSlider.setShowTickLabels(true);
        moveSlider.setShowTickMarks(true);
        moveSlider.setMajorTickUnit(100);
        moveSlider.setMinorTickCount(5);
        moveSlider.setBlockIncrement(1);
        moveSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!modelRoot.getChildren().isEmpty()) {
                modelRoot.getChildren().get(0).setTranslateY(newVal.doubleValue());
            }
        });

        // Botones de escala
        Button btnPlus = new Button("+");
        Button btnMinus = new Button("-");
        btnPlus.setMaxWidth(Double.MAX_VALUE);
        btnMinus.setMaxWidth(Double.MAX_VALUE);
        btnPlus.setOnAction(e -> {
            if (!modelRoot.getChildren().isEmpty()) {
                MeshView mesh = (MeshView) modelRoot.getChildren().get(0);
                mesh.setScaleX(mesh.getScaleX() * 1.1);
                mesh.setScaleY(mesh.getScaleY() * 1.1);
                mesh.setScaleZ(mesh.getScaleZ() * 1.1);
            }
        });
        btnMinus.setOnAction(e -> {
            if (!modelRoot.getChildren().isEmpty()) {
                MeshView mesh = (MeshView) modelRoot.getChildren().get(0);
                mesh.setScaleX(mesh.getScaleX() / 1.1);
                mesh.setScaleY(mesh.getScaleY() / 1.1);
                mesh.setScaleZ(mesh.getScaleZ() / 1.1);
            }
        });

        VBox scaleControls = new VBox(5, btnPlus, btnMinus);
        scaleControls.setPadding(new Insets(5));

        BorderPane modelPane = new BorderPane();
        modelPane.setCenter(modelScene);
        modelPane.setBottom(moveSlider);
        modelPane.setRight(scaleControls);

        VBox modelBox = new VBox(modelPane);
        VBox.setVgrow(modelPane, Priority.ALWAYS);

        grid.add(modelBox, 0, 1);
        GridPane.setHgrow(modelBox, Priority.ALWAYS);
        GridPane.setVgrow(modelBox, Priority.ALWAYS);

        // Bottom-right: chart
        NumberAxis xAxis = new NumberAxis();
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel("t");
        LineChart<Number, Number> lineChart = new LineChart<>(xAxis, yAxis);
        lineChart.setAnimated(false);
        lineChart.setLegendVisible(false);
        series = new XYChart.Series<>();
        lineChart.getData().add(series);
        grid.add(lineChart, 1, 1);
        GridPane.setHgrow(lineChart, Priority.ALWAYS);
        GridPane.setVgrow(lineChart, Priority.ALWAYS);

        Scene scene = new Scene(grid, 1200, 800);
        stage.setScene(scene);
        stage.show();

        startDataFeed();
    }

    private void setupMesh(MeshView mesh, Group root) {
        mesh.setScaleX(0.5);
        mesh.setScaleY(0.5);
        mesh.setScaleZ(0.5);

        PhongMaterial mat = new PhongMaterial();
        mat.setDiffuseColor(Color.SILVER);
        mesh.setMaterial(mat);

        rotateX = new Rotate(-90, Rotate.X_AXIS);
        rotateY = new Rotate(0, Rotate.Y_AXIS);
        rotateZ = new Rotate(0, Rotate.Z_AXIS);
        mesh.getTransforms().addAll(rotateX, rotateY, rotateZ);

        root.getChildren().add(mesh);
    }

    private void startDataFeed() {
        Timeline timeline = new Timeline(new KeyFrame(Duration.millis(500), ev -> {
            double temperatura = 20 + Math.random() * 10;
            double presion = 1000 + Math.random() * 20;
            double humedad = 40 + Math.random() * 30;
            double altitud = 1500 + Math.random() * 50;
            double latitud = 20.67 + (Math.random() - 0.5) * 0.01;
            double longitud = -103.34 + (Math.random() - 0.5) * 0.01;

            double rotXVal = rotateX.getAngle() + (Math.random() - 0.5) * 2;
            double rotYVal = rotateY.getAngle() + (Math.random() - 0.5) * 2;
            double rotZVal = rotateZ.getAngle() + (Math.random() - 0.5) * 2;
            rotateX.setAngle(rotXVal);
            rotateY.setAngle(rotYVal);
            rotateZ.setAngle(rotZVal);

            String dataLine = String.format(
                    "Temperatura=%.2f, Presion=%.2f, Humedad=%.2f, Altitud=%.2f, Lat=%.5f, Lon=%.5f, InclinacionX=%.2f, Y=%.2f, Z=%.2f",
                    temperatura, presion, humedad, altitud, latitud, longitud, rotXVal, rotYVal, rotZVal
            );
            terminal.appendText(dataLine + "\n");

            series.getData().add(new XYChart.Data<>(xCounter, temperatura));
            if (series.getData().size() > 100) series.getData().remove(0);
            xCounter++;
        }));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
    }

    private InputStream getResourceAsStream(String path) {
        return MainApp.class.getResourceAsStream(path);
    }

    private String loadShapefileAsGeoJSON(String relativePath) {
        try {
            File shpFile = new File(getClass().getResource(relativePath).toURI());
            Map<String, Object> map = new HashMap<>();
            map.put("url", shpFile.toURI().toURL());

            DataStore dataStore = DataStoreFinder.getDataStore(map);
            String typeName = dataStore.getTypeNames()[0];
            FeatureSource<SimpleFeatureType, SimpleFeature> source = dataStore.getFeatureSource(typeName);
            SimpleFeatureCollection collection = (SimpleFeatureCollection) source.getFeatures();

            FeatureJSON fjson = new FeatureJSON();
            StringWriter writer = new StringWriter();
            fjson.writeFeatureCollection(collection, writer);
            dataStore.dispose();
            return writer.toString();
        } catch (Exception e) {
            terminal.appendText("[ERROR] Falló convertir Shapefile a GeoJSON: " + e.getMessage() + "\n");
            return "{}";
        }
    }

    public static void main(String[] args) {
        launch();
    }

    // ------------------- OBJ Loader -------------------
    static class ObjLoader {
        public static MeshView loadMeshViewFromOBJ(InputStream is) throws IOException {
            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            List<Integer> faces = new ArrayList<>();
            List<float[]> vList = new ArrayList<>();
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("v ")) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 4) {
                        float x = Float.parseFloat(parts[1]);
                        float y = Float.parseFloat(parts[2]);
                        float z = Float.parseFloat(parts[3]);
                        vList.add(new float[]{x, y, z});
                    }
                } else if (line.startsWith("f ")) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 4) {
                        for (int i = 1; i <= 3; i++) {
                            String token = parts[i];
                            String idxStr = token.split("/")[0];
                            int idx = Integer.parseInt(idxStr);
                            faces.add(idx - 1);
                        }
                    }
                }
            }
            float[] points = new float[vList.size() * 3];
            for (int i = 0; i < vList.size(); i++) {
                float[] v = vList.get(i);
                points[i * 3] = v[0];
                points[i * 3 + 1] = v[1];
                points[i * 3 + 2] = v[2];
            }

            float[] texCoords = new float[]{0, 0};
            int[] facesArray = new int[faces.size() * 2];
            for (int i = 0; i < faces.size(); i++) {
                facesArray[i * 2] = faces.get(i);
                facesArray[i * 2 + 1] = 0;
            }
            TriangleMesh mesh = new TriangleMesh();
            mesh.getPoints().setAll(points);
            mesh.getTexCoords().setAll(texCoords);
            mesh.getFaces().setAll(facesArray);
            return new MeshView(mesh);
        }
    }

    // ------------------- STL Loader -------------------
    static class StlLoader {
        public static MeshView loadMeshViewFromSTL(InputStream is) throws Exception {
            is.mark(1024);
            byte[] header = new byte[80];
            int read = is.read(header);
            is.reset();
            String headerStr = new String(header, 0, read, StandardCharsets.US_ASCII).trim();

            if (headerStr.startsWith("solid")) {
                return loadAsciiSTL(is);
            } else {
                return loadBinarySTL(is);
            }
        }

        private static MeshView loadAsciiSTL(InputStream is) throws Exception {
            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            List<Float> verts = new ArrayList<>();
            List<Integer> faces = new ArrayList<>();
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim().toLowerCase();
                if (line.startsWith("vertex")) {
                    String[] parts = line.split("\\s+");
                    verts.add(Float.parseFloat(parts[1]));
                    verts.add(Float.parseFloat(parts[2]));
                    verts.add(Float.parseFloat(parts[3]));
                }
            }
            int numTriangles = verts.size() / 9;
            for (int i = 0; i < numTriangles; i++) {
                int base = i * 3;
                faces.add(base);
                faces.add(base + 1);
                faces.add(base + 2);
            }
            return buildMesh(verts, faces);
        }

        private static MeshView loadBinarySTL(InputStream is) throws Exception {
            byte[] header = new byte[80];
            is.read(header);
            byte[] countBytes = new byte[4];
            is.read(countBytes);
            int numTriangles = java.nio.ByteBuffer.wrap(countBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt();

            List<Float> verts = new ArrayList<>();
            List<Integer> faces = new ArrayList<>();
            byte[] buffer = new byte[50];
            int vertIndex = 0;
            for (int i = 0; i < numTriangles; i++) {
                int read = is.read(buffer);
                if (read < 50) break;
                for (int j = 0; j < 3; j++) {
                    float x = java.nio.ByteBuffer.wrap(buffer, 12 + j * 12, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getFloat();
                    float y = java.nio.ByteBuffer.wrap(buffer, 12 + j * 12 + 4, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getFloat();
                    float z = java.nio.ByteBuffer.wrap(buffer, 12 + j * 12 + 8, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getFloat();
                    verts.add(x);
                    verts.add(y);
                    verts.add(z);
                }
                faces.add(vertIndex++);
                faces.add(vertIndex++);
                faces.add(vertIndex++);
            }
            return buildMesh(verts, faces);
        }

        private static MeshView buildMesh(List<Float> verts, List<Integer> faces) {
            float[] points = new float[verts.size()];
            for (int i = 0; i < verts.size(); i++) points[i] = verts.get(i);
            float[] texCoords = new float[]{0, 0};
            int[] facesArray = new int[faces.size() * 2];
            for (int i = 0; i < faces.size(); i++) {
                facesArray[i * 2] = faces.get(i);
                facesArray[i * 2 + 1] = 0;
            }
            TriangleMesh mesh = new TriangleMesh();
            mesh.getPoints().setAll(points);
            mesh.getTexCoords().setAll(texCoords);
            mesh.getFaces().setAll(facesArray);
            return new MeshView(mesh);
        }
    }
}
