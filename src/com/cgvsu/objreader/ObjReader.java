package com.cgvsu.objreader;

import com.cgvsu.math.Vector2f;
import com.cgvsu.math.Vector3f;
import com.cgvsu.model.Model;
import com.cgvsu.model.Polygon;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Scanner;

public class ObjReader {

	private static final String OBJ_VERTEX_TOKEN = "v";
	private static final String OBJ_TEXTURE_TOKEN = "vt";
	private static final String OBJ_NORMAL_TOKEN = "vn";
	private static final String OBJ_FACE_TOKEN = "f";

	public static Model read(String fileContent) {
		if (fileContent == null) {
			throw new ObjReaderException("File content is null.", 0);
		}

		Model result = new Model();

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
				case OBJ_FACE_TOKEN -> result.polygons.add(parseFace(wordsInLine, lineInd));
				default -> {}
			}
		}

		if (result.vertices.isEmpty()) {
			throw new ObjReaderException("The model does not contain vertices.", 0);
		}
		if (result.polygons.isEmpty()) {
			throw new ObjReaderException("The model does not contain polygons.", 0);
		}

		return result;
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

	protected static Polygon parseFace(final ArrayList<String> wordsInLineWithoutToken, int lineInd) {
		ArrayList<Integer> onePolygonVertexIndices = new ArrayList<Integer>();
		ArrayList<Integer> onePolygonTextureVertexIndices = new ArrayList<Integer>();
		ArrayList<Integer> onePolygonNormalIndices = new ArrayList<Integer>();

		for (String s : wordsInLineWithoutToken) {
			parseFaceWord(s, onePolygonVertexIndices, onePolygonTextureVertexIndices, onePolygonNormalIndices, lineInd);
		}

		Polygon result = new Polygon();
		result.setVertexIndices(onePolygonVertexIndices);
		result.setTextureVertexIndices(onePolygonTextureVertexIndices);
		result.setNormalIndices(onePolygonNormalIndices);
		return result;
	}

	// Обратите внимание, что для чтения полигонов я выделил еще один вспомогательный метод.
	// Это бывает очень полезно и с точки зрения структурирования алгоритма в голове, и с точки зрения тестирования.
	// В радикальных случаях не бойтесь выносить в отдельные методы и тестировать код из одной-двух строчек.
	protected static void parseFaceWord(
			String wordInLine,
			ArrayList<Integer> onePolygonVertexIndices,
			ArrayList<Integer> onePolygonTextureVertexIndices,
			ArrayList<Integer> onePolygonNormalIndices,
			int lineInd) {
		try {
			String[] wordIndices = wordInLine.split("/");
			switch (wordIndices.length) {
				case 1 -> {
					onePolygonVertexIndices.add(Integer.parseInt(wordIndices[0]) - 1);
				}
				case 2 -> {
					onePolygonVertexIndices.add(Integer.parseInt(wordIndices[0]) - 1);
					onePolygonTextureVertexIndices.add(Integer.parseInt(wordIndices[1]) - 1);
				}
				case 3 -> {
					onePolygonVertexIndices.add(Integer.parseInt(wordIndices[0]) - 1);
					onePolygonNormalIndices.add(Integer.parseInt(wordIndices[2]) - 1);
					if (!wordIndices[1].equals("")) {
						onePolygonTextureVertexIndices.add(Integer.parseInt(wordIndices[1]) - 1);
					}
				}
				default -> {
					throw new ObjReaderException("Invalid element size.", lineInd);
				}
			}

		} catch(NumberFormatException e) {
			throw new ObjReaderException("Failed to parse int value.", lineInd);

		} catch(IndexOutOfBoundsException e) {
			throw new ObjReaderException("Too few arguments.", lineInd);
		}
	}
}
