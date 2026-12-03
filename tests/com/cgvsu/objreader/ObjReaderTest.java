package com.cgvsu.objreader;

import com.cgvsu.math.Vector3f;
import com.cgvsu.model.Model;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;

class       ObjReaderTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    public void testParseVertex01() {
        final ArrayList<String> wordsInLineWithoutToken = new ArrayList<>(Arrays.asList("1.01", "1.02", "1.03"));
        final Vector3f result = ObjReader.parseVertex(wordsInLineWithoutToken, 5);
        final Vector3f expectedResult = new Vector3f(1.01f, 1.02f, 1.03f);
        Assertions.assertTrue(result.equals(expectedResult));
    }

    @Test
    public void testParseVertex02() {
        final ArrayList<String> wordsInLineWithoutToken = new ArrayList<>(Arrays.asList("ab", "o", "ba"));
        try {
            ObjReader.parseVertex(wordsInLineWithoutToken, 10);
            Assertions.fail();

        } catch (ObjReaderException exception) {
            String expectedError = "Error parsing OBJ file on line: 10. Failed to parse float value.";
            Assertions.assertEquals(expectedError, exception.getMessage());
        }
    }

    @Test
    public void testParseVertex03() {
        final ArrayList<String> wordsInLineWithoutToken = new ArrayList<>(Arrays.asList("1.0", "2.0"));
        try {
            ObjReader.parseVertex(wordsInLineWithoutToken, 10);
            Assertions.fail();

        } catch (ObjReaderException exception) {
            String expectedError = "Error parsing OBJ file on line: 10. Too few vertex arguments.";
            Assertions.assertEquals(expectedError, exception.getMessage());
        }
    }

    @Test
    public void testParseVertex04() {
        ArrayList<String> wordsInLineWithoutToken = new ArrayList<>(Arrays.asList("1.0", "2.0", "3.0", "4.0"));
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.parseVertex(wordsInLineWithoutToken, 10));
        Assertions.assertEquals("Error parsing OBJ file on line: 10. Too many vertex arguments.",
                exception.getMessage());
    }

    @Test
    public void testParseTextureVertexRejectsExtraValue() {
        ArrayList<String> values = new ArrayList<>(Arrays.asList("0.2", "0.7", "1.0"));
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.parseTextureVertex(values, 4));
        Assertions.assertEquals("Error parsing OBJ file on line: 4. Too many texture vertex arguments.",
                exception.getMessage());
    }

    @Test
    public void testParseNormalRejectsNotANumber() {
        ArrayList<String> values = new ArrayList<>(Arrays.asList("0", "NaN", "1"));
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.parseNormal(values, 7));
        Assertions.assertEquals("Error parsing OBJ file on line: 7. Failed to parse float value.",
                exception.getMessage());
    }

    @Test
    public void testReadSkipsBlankLinesAndComments() {
        String content = "\n# triangle\n  v 0 0 0   # first vertex\n"
                + "v 1 0 0\nv 0 1 0\nf 1 2 3\n";

        Model model = ObjReader.read(content);

        Assertions.assertEquals(3, model.vertices.size());
        Assertions.assertEquals(1, model.polygons.size());
    }

    @Test
    public void testReadReportsPhysicalLineNumber() {
        String content = "\n# a comment\nv 1 bad 3\n";
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read(content));
        Assertions.assertEquals("Error parsing OBJ file on line: 3. Failed to parse float value.",
                exception.getMessage());
    }

    @Test
    public void testReadRejectsFileWithoutVertices() {
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read("# empty OBJ file\n"));
        Assertions.assertEquals("Error parsing OBJ file on line: 0. The model does not contain vertices.",
                exception.getMessage());
    }

    @Test
    public void testReadRejectsFileWithoutPolygons() {
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read("v 0 0 0\nv 1 0 0\nv 0 1 0\n"));
        Assertions.assertEquals("Error parsing OBJ file on line: 0. The model does not contain polygons.",
                exception.getMessage());
    }

    @Test
    public void testFaceUsesZeroBasedVertexIndices() {
        Model model = ObjReader.read("v 0 0 0\nv 1 0 0\nv 0 1 0\nf 1 2 3\n");

        Assertions.assertEquals(Arrays.asList(0, 1, 2), model.polygons.get(0).getVertexIndices());
    }

    @Test
    public void testFaceSupportsNegativeRelativeIndices() {
        Model model = ObjReader.read("v 0 0 0\nv 1 0 0\nv 0 1 0\nf -3 -2 -1\n");

        Assertions.assertEquals(Arrays.asList(0, 1, 2), model.polygons.get(0).getVertexIndices());
    }

    @Test
    public void testFaceSupportsTextureCoordinatesAndNormals() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\n"
                + "vt 0 0\nvt 1 0\nvt 0 1\nvn 0 0 1\n"
                + "f 1/1/1 2/2/1 3/3/1\n";

        Model model = ObjReader.read(content);

        Assertions.assertEquals(Arrays.asList(0, 1, 2), model.polygons.get(0).getTextureVertexIndices());
        Assertions.assertEquals(Arrays.asList(0, 0, 0), model.polygons.get(0).getNormalIndices());
    }

    @Test
    public void testFaceSupportsNormalsWithoutTextureCoordinates() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\nvn 0 0 1\n"
                + "f 1//1 2//1 3//1\n";

        Model model = ObjReader.read(content);

        Assertions.assertTrue(model.polygons.get(0).getTextureVertexIndices().isEmpty());
        Assertions.assertEquals(Arrays.asList(0, 0, 0), model.polygons.get(0).getNormalIndices());
    }

    @Test
    public void testFaceRejectsZeroIndex() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\nf 0 2 3\n";
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read(content));

        Assertions.assertEquals("Error parsing OBJ file on line: 4. OBJ indices cannot be zero.",
                exception.getMessage());
    }

    @Test
    public void testFaceRejectsOutOfRangeIndex() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\nf 1 2 4\n";
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read(content));

        Assertions.assertEquals("Error parsing OBJ file on line: 4. vertex index is outside the available range.",
                exception.getMessage());
    }

    @Test
    public void testFaceRejectsPolygonWithTooFewVertices() {
        String content = "v 0 0 0\nv 1 0 0\nf 1 2\n";
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read(content));

        Assertions.assertEquals("Error parsing OBJ file on line: 3. A polygon must have at least three vertices.",
                exception.getMessage());
    }

    @Test
    public void testReadRejectsPolygonsWithDifferentTextureData() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\n"
                + "vt 0 0\nvt 1 0\nvt 0 1\n"
                + "f 1/1 2/2 3/3\nf 1 2 3\n";
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read(content));

        Assertions.assertEquals("Error parsing OBJ file on line: 8. Polygons have inconsistent texture indices.",
                exception.getMessage());
    }

    @Test
    public void testReadFromFileSupportsSpacesAndCyrillicPath() throws IOException {
        Path filePath = temporaryDirectory.resolve("модель с пробелом.obj");
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\nf 1 2 3\n";
        Files.writeString(filePath, content, StandardCharsets.UTF_8);

        Model model = ObjReader.readFromFile(filePath);

        Assertions.assertEquals(3, model.vertices.size());
        Assertions.assertEquals(1, model.polygons.size());
    }

    @Test
    public void testReadFromFileReportsMissingFile() {
        Path missingFile = temporaryDirectory.resolve("нет такого файла.obj");
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.readFromFile(missingFile));

        Assertions.assertTrue(exception.getMessage().contains(missingFile.toString()));
    }

    @Test
    public void testNegativeTextureAndNormalIndices() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\n"
                + "vt 0 0\nvt 1 0\nvt 0 1\n"
                + "vn 0 0 1\n"
                + "f -3/-3/-1 -2/-2/-1 -1/-1/-1\n";

        Model model = ObjReader.read(content);

        Assertions.assertEquals(Arrays.asList(0, 1, 2),
                model.polygons.get(0).getTextureVertexIndices());
        Assertions.assertEquals(Arrays.asList(0, 0, 0),
                model.polygons.get(0).getNormalIndices());
    }

    @Test
    public void testFaceCanUseTextureCoordinatesWithoutNormals() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\n"
                + "vt 0 0\nvt 1 0\nvt 0 1\n"
                + "f 1/1 2/2 3/3\n";

        Model model = ObjReader.read(content);

        Assertions.assertEquals(Arrays.asList(0, 1, 2),
                model.polygons.get(0).getTextureVertexIndices());
        Assertions.assertTrue(model.polygons.get(0).getNormalIndices().isEmpty());
    }

    @Test
    public void testFaceRejectsNegativeTextureIndexOutsideRange() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\n"
                + "vt 0 0\nvt 1 0\nvt 0 1\n"
                + "f 1/-4 2/-2 3/-1\n";
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read(content));

        Assertions.assertEquals("Error parsing OBJ file on line: 7. texture vertex index is outside the available range.",
                exception.getMessage());
    }

    @Test
    public void testFaceRejectsMissingNormalIndex() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\n"
                + "vt 0 0\nvt 1 0\nvt 0 1\n"
                + "vn 0 0 1\n"
                + "f 1/1/ 2/2/1 3/3/1\n";
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read(content));

        Assertions.assertEquals("Error parsing OBJ file on line: 8. Normal index is missing in 1/1/.",
                exception.getMessage());
    }

    @Test
    public void testFaceRejectsMixedTextureIndices() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\n"
                + "vt 0 0\nvt 1 0\nvt 0 1\n"
                + "f 1/1 2 3/3\n";
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read(content));

        Assertions.assertEquals("Error parsing OBJ file on line: 7. Polygon has inconsistent texture indices.",
                exception.getMessage());
    }

    @Test
    public void testReadRejectsPolygonsWithDifferentNormalData() {
        String content = "v 0 0 0\nv 1 0 0\nv 0 1 0\nvn 0 0 1\n"
                + "f 1//1 2//1 3//1\nf 1 2 3\n";
        ObjReaderException exception = Assertions.assertThrows(ObjReaderException.class,
                () -> ObjReader.read(content));

        Assertions.assertEquals("Error parsing OBJ file on line: 6. Polygons have inconsistent normal indices.",
                exception.getMessage());
    }
}
