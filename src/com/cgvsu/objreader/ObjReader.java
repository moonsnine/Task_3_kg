package com.cgvsu.objreader;

import com.cgvsu.math.Vector2f;
import com.cgvsu.math.Vector3f;
import com.cgvsu.model.Model;
import com.cgvsu.model.Polygon;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Scanner;

public class ObjReader {

	private static final String OBJ_VERTEX_TOKEN = "v";
	private static final String OBJ_TEXTURE_TOKEN = "vt";
	private static final String OBJ_NORMAL_TOKEN = "vn";
	private static final String OBJ_FACE_TOKEN = "f";

	public static Model readFromFile(Path filePath) {
		if (filePath == null) {
			throw new ObjReaderException("File path is null.", 0);
		}

		try {
			String fileContent = Files.readString(filePath, StandardCharsets.UTF_8);
			return read(fileContent);
		} catch (IOException exception) {
			throw new ObjReaderException("Cannot read file '" + filePath + "': "
					+ exception.getMessage(), 0);
		}
	}

	public static Model read(String fileContent) {
		if (fileContent == null) {
			throw new ObjReaderException("File content is null.", 0);
		}

		Model result = new Model();
		ArrayList<Integer> polygonLines = new ArrayList<>();

		int lineInd = 0;
		Scanner scanner = new Scanner(fileContent);
		while (scanner.hasNextLine()) {
			++lineInd;
			String line = scanner.nextLine();
			int commentStart = line.indexOf('#');
			if (commentStart >= 0) {
				line = line.substring(0, commentStart);
			}
			line = line.trim();
			if (line.isEmpty()) {
				continue;
			}
			ArrayList<String> wordsInLine = new ArrayList<>(Arrays.asList(line.split("\\s+")));

			final String token = wordsInLine.get(0);
			wordsInLine.remove(0);

			switch (token) {
				// Для структур типа вершин методы написаны так, чтобы ничего не знать о внешней среде.
				// Они принимают только то, что им нужно для работы, а возвращают только то, что могут создать.
				// Исключение - индекс строки. Он прокидывается, чтобы выводить сообщение об ошибке.
				// Могло быть иначе. Например, метод parseVertex мог вместо возвращения вершины принимать вектор вершин
				// модели или сам класс модели, работать с ним.
				// Но такой подход может привести к большему количеству ошибок в коде. Например, в нем что-то может
				// тайно сделаться с классом модели.
				// А еще это портит читаемость
				// И не стоит забывать про тесты. Чем проще вам задать данные для теста, проверить, что метод рабочий,
				// тем лучше.
				case OBJ_VERTEX_TOKEN -> result.vertices.add(parseVertex(wordsInLine, lineInd));
				case OBJ_TEXTURE_TOKEN -> result.textureVertices.add(parseTextureVertex(wordsInLine, lineInd));
				case OBJ_NORMAL_TOKEN -> result.normals.add(parseNormal(wordsInLine, lineInd));
				case OBJ_FACE_TOKEN -> {
					result.polygons.add(parseFace(wordsInLine, result, lineInd));
					polygonLines.add(lineInd);
				}
				default -> {}
			}
		}

		if (result.vertices.isEmpty()) {
			throw new ObjReaderException("The model does not contain vertices.", 0);
		}
		if (result.polygons.isEmpty()) {
			throw new ObjReaderException("The model does not contain polygons.", 0);
		}
		checkPolygonAttributes(result.polygons, polygonLines);

		return result;
	}

	private static void checkPolygonAttributes(ArrayList<Polygon> polygons, ArrayList<Integer> lines) {
		boolean hasTextureIndices = !polygons.get(0).getTextureVertexIndices().isEmpty();
		boolean hasNormalIndices = !polygons.get(0).getNormalIndices().isEmpty();

		for (int i = 1; i < polygons.size(); i++) {
			Polygon polygon = polygons.get(i);
			if (hasTextureIndices != !polygon.getTextureVertexIndices().isEmpty()) {
				throw new ObjReaderException("Polygons have inconsistent texture indices.", lines.get(i));
			}
			if (hasNormalIndices != !polygon.getNormalIndices().isEmpty()) {
				throw new ObjReaderException("Polygons have inconsistent normal indices.", lines.get(i));
			}
		}
	}

	// Всем методам кроме основного я поставил модификатор доступа protected, чтобы обращаться к ним в тестах
	protected static Vector3f parseVertex(final ArrayList<String> wordsInLineWithoutToken, int lineInd) {
		checkArgumentCount(wordsInLineWithoutToken, 3, "vertex", lineInd);
		return new Vector3f(
				parseFloat(wordsInLineWithoutToken.get(0), lineInd),
				parseFloat(wordsInLineWithoutToken.get(1), lineInd),
				parseFloat(wordsInLineWithoutToken.get(2), lineInd));
	}

	protected static Vector2f parseTextureVertex(final ArrayList<String> wordsInLineWithoutToken, int lineInd) {
		checkArgumentCount(wordsInLineWithoutToken, 2, "texture vertex", lineInd);
		return new Vector2f(
				parseFloat(wordsInLineWithoutToken.get(0), lineInd),
				parseFloat(wordsInLineWithoutToken.get(1), lineInd));
	}

	protected static Vector3f parseNormal(final ArrayList<String> wordsInLineWithoutToken, int lineInd) {
		checkArgumentCount(wordsInLineWithoutToken, 3, "normal", lineInd);
		return new Vector3f(
				parseFloat(wordsInLineWithoutToken.get(0), lineInd),
				parseFloat(wordsInLineWithoutToken.get(1), lineInd),
				parseFloat(wordsInLineWithoutToken.get(2), lineInd));
	}

	private static void checkArgumentCount(ArrayList<String> arguments, int expectedCount,
	                                      String elementName, int lineInd) {
		if (arguments.size() < expectedCount) {
			throw new ObjReaderException("Too few " + elementName + " arguments.", lineInd);
		}
		if (arguments.size() > expectedCount) {
			throw new ObjReaderException("Too many " + elementName + " arguments.", lineInd);
		}
	}

	private static float parseFloat(String value, int lineInd) {
		try {
			float parsedValue = Float.parseFloat(value);
			if (Float.isNaN(parsedValue) || Float.isInfinite(parsedValue)) {
				throw new NumberFormatException();
			}
			return parsedValue;
		} catch (NumberFormatException exception) {
			throw new ObjReaderException("Failed to parse float value.", lineInd);
		}
	}

	protected static Polygon parseFace(final ArrayList<String> faceWords, Model model, int lineInd) {
		if (faceWords.size() < 3) {
			throw new ObjReaderException("A polygon must have at least three vertices.", lineInd);
		}

		ArrayList<Integer> vertexIndices = new ArrayList<>();
		ArrayList<Integer> textureIndices = new ArrayList<>();
		ArrayList<Integer> normalIndices = new ArrayList<>();
		Boolean hasTextureIndices = null;
		Boolean hasNormalIndices = null;

		for (String faceWord : faceWords) {
			String[] indices = faceWord.split("/", -1);
			if (indices.length > 3 || indices[0].isEmpty()) {
				throw new ObjReaderException("Invalid face element: " + faceWord + ".", lineInd);
			}

			boolean hasTexture = indices.length >= 2 && !indices[1].isEmpty();
			boolean hasNormal = indices.length == 3 && !indices[2].isEmpty();
			if (indices.length == 2 && !hasTexture) {
				throw new ObjReaderException("Texture index is missing in " + faceWord + ".", lineInd);
			}
			if (indices.length == 3 && !hasNormal) {
				throw new ObjReaderException("Normal index is missing in " + faceWord + ".", lineInd);
			}

			if (hasTextureIndices != null && hasTextureIndices != hasTexture) {
				throw new ObjReaderException("Polygon has inconsistent texture indices.", lineInd);
			}
			if (hasNormalIndices != null && hasNormalIndices != hasNormal) {
				throw new ObjReaderException("Polygon has inconsistent normal indices.", lineInd);
			}
			hasTextureIndices = hasTexture;
			hasNormalIndices = hasNormal;

			vertexIndices.add(parseIndex(indices[0], model.vertices.size(), "vertex", lineInd));
			if (hasTexture) {
				textureIndices.add(parseIndex(indices[1], model.textureVertices.size(),
						"texture vertex", lineInd));
			}
			if (hasNormal) {
				normalIndices.add(parseIndex(indices[2], model.normals.size(), "normal", lineInd));
			}
		}

		Polygon polygon = new Polygon();
		polygon.setVertexIndices(vertexIndices);
		polygon.setTextureVertexIndices(textureIndices);
		polygon.setNormalIndices(normalIndices);
		return polygon;
	}

	private static int parseIndex(String text, int availableCount, String elementName, int lineInd) {
		final int fileIndex;
		try {
			fileIndex = Integer.parseInt(text);
		} catch (NumberFormatException exception) {
			throw new ObjReaderException("Invalid " + elementName + " index: " + text + ".", lineInd);
		}

		if (fileIndex == 0) {
			throw new ObjReaderException("OBJ indices cannot be zero.", lineInd);
		}

		int zeroBasedIndex = fileIndex > 0 ? fileIndex - 1 : availableCount + fileIndex;
		if (zeroBasedIndex < 0 || zeroBasedIndex >= availableCount) {
			throw new ObjReaderException(elementName + " index is outside the available range.", lineInd);
		}
		return zeroBasedIndex;
	}
}
