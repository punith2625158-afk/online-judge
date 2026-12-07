package dev.onlinejudge;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ProblemControllerTest {
 @Test void catalogHasUniqueIds(){var problems=new ProblemController().problems(); assertFalse(problems.isEmpty()); assertEquals(problems.size(),problems.stream().map(ProblemController.Problem::id).distinct().count());}
}