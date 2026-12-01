package employee.managment.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@ControllerAdvice(annotations = Controller.class)
public class UiExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(ResourceNotFoundException ex, Model model) {
        model.addAttribute("statusCode", 404);
        model.addAttribute("errorTitle", "Not found");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error/error";
    }

    @ExceptionHandler(InvalidStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String handleInvalidState(InvalidStateException ex, Model model) {
        model.addAttribute("statusCode", 409);
        model.addAttribute("errorTitle", "Not allowed right now");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error/error";
    }

    /** Malformed query values such as ?week=abc or ?status=FOO render a styled 400 page, not a stack trace. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleTypeMismatch(MethodArgumentTypeMismatchException ex, Model model) {
        model.addAttribute("statusCode", 400);
        model.addAttribute("errorTitle", "That link isn't valid");
        model.addAttribute("errorMessage", "The value '" + ex.getValue() + "' isn't valid for " + ex.getName()
                + ". Go back and pick it from the page instead of editing the address.");
        return "error/error";
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleMissingParam(MissingServletRequestParameterException ex, Model model) {
        model.addAttribute("statusCode", 400);
        model.addAttribute("errorTitle", "Something is missing");
        model.addAttribute("errorMessage", "The request needs a " + ex.getParameterName() + " value. Go back and try again.");
        return "error/error";
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String handleAccessDenied(AccessDeniedException ex, Model model) {
        model.addAttribute("statusCode", 403);
        model.addAttribute("errorTitle", "No access");
        model.addAttribute("errorMessage", "Your account doesn't have permission for this. Ask the People team if you think it should.");
        return "error/error";
    }
}
