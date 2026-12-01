package com.unitymobile.app.demos;

import com.unitymobile.engine.animation.Animator;
import com.unitymobile.engine.animation.AnimationClip;
import com.unitymobile.engine.scene.Component;
import com.unitymobile.engine.time.Time;

/**
 * Robot demo state machine: cycles Idle → March → Wave on tap, then returns to Idle.
 * Lives on the robot root (the same object that carries the {@link Animator}).
 */
public final class RobotController extends Component {

    public enum Mode { IDLE, MARCH, WAVE }

    private Animator animator;
    private Mode mode = Mode.IDLE;
    private float waveStartedAt = -1f;

    @Override
    public void awake() {
        animator = getGameObject().getComponent(Animator.class);
    }

    @Override
    public void update() {
        if (animator == null) {
            return;
        }
        if (mode == Mode.WAVE && waveStartedAt > 0f && Time.getTime() - waveStartedAt > 2.7f) {
            animator.crossFade("Idle", 0.35f);
            mode = Mode.IDLE;
            waveStartedAt = -1f;
        }
    }

    /** Advance to the next showcase mode (called on tap). */
    public Mode nextMode() {
        switch (mode) {
            case IDLE:
                mode = Mode.MARCH;
                animator.crossFade("March", 0.4f);
                break;
            case MARCH:
                mode = Mode.WAVE;
                animator.crossFade("Wave", 0.35f);
                waveStartedAt = Time.getTime();
                break;
            case WAVE:
            default:
                mode = Mode.IDLE;
                animator.crossFade("Idle", 0.35f);
                waveStartedAt = -1f;
                break;
        }
        return mode;
    }

    public Mode getMode() {
        return mode;
    }

    /** Short label for the HUD chip. */
    public String modeLabel() {
        switch (mode) {
            case IDLE:
                return "Idle — robot standing by";
            case MARCH:
                return "March — walk cycle in place";
            case WAVE:
            default:
                return "Wave — tap to return to idle";
        }
    }
}
