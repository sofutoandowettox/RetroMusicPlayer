package code.name.monkey.retromusic.dialogs

import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import androidx.core.view.isVisible
import code.name.monkey.retromusic.databinding.DialogPlaybackSpeedBinding
import code.name.monkey.retromusic.extensions.accent
import code.name.monkey.retromusic.helper.MusicPlayerRemote
import code.name.monkey.retromusic.service.RetroExoPlayer
import code.name.monkey.retromusic.util.PreferenceUtil
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.slider.Slider
import kotlin.math.roundToInt

class PlaybackSpeedDialog : BottomSheetDialogFragment() {
    private var previewing = false

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val sheet = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        val binding = DialogPlaybackSpeedBinding.inflate(layoutInflater)
        sheet.setContentView(binding.root)
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        with(binding) {
            val speed = playbackSpeedSlider
            val pitch = playbackPitchSlider
            val wet = playbackReverbSlider
            val size = roomSizeSlider
            val roomAvailable = !PreferenceUtil.isCrossfadeEnabled
            wet.isEnabled = roomAvailable
            size.isEnabled = roomAvailable
            listOf(presetRoom, presetSoft, presetNight, presetDream).forEach { it.isEnabled = roomAvailable }
            crossfadeHint.isVisible = !roomAvailable
            speed.value = PreferenceUtil.playbackSpeed
            pitch.value = PreferenceUtil.playbackPitch
            wet.value = PreferenceUtil.reverbAmount
            size.value = PreferenceUtil.reverbSize
            linkPitch.isChecked = PreferenceUtil.linkedSpeed && speed.value == pitch.value
            pitchControls.isVisible = !linkPitch.isChecked

            fun updateLabels() {
                speedValue.text = "%.2f×".format(speed.value)
                pitchValue.text = "%.2f×".format(pitch.value)
                reverbValue.text = "%d%%".format((100 * wet.value).roundToInt())
                presetSlow.isChecked = speed.value == 0.85f && pitch.value == speed.value && wet.value == 0f
                presetFast.isChecked = speed.value == 1.2f && pitch.value == speed.value && wet.value == 0f
                sizeValue.text = "%d%%".format((100 * size.value / 0.95f).roundToInt())
                fun matches(rate: Float, mix: Float, room: Float) = speed.value == rate &&
                    pitch.value == rate && wet.value == mix && size.value == room
                presetRoom.isChecked = matches(0.8f, 0.3f, 0.7f)
                presetSoft.isChecked = matches(0.9f, 0.2f, 0.55f)
                presetNight.isChecked = matches(0.8f, 0.35f, 0.75f)
                presetDream.isChecked = matches(0.65f, 0.5f, 0.85f)
            }
            fun preview() {
                val player = MusicPlayerRemote.musicService?.playback as? RetroExoPlayer ?: return
                previewing = true
                player.previewEffects(speed.value, pitch.value, wet.value, size.value)
            }
            fun preset(rate: Float, amount: Float, room: Float = 0.7f) {
                size.value = room
                speed.value = rate
                pitch.value = rate
                wet.value = amount
                linkPitch.isChecked = true
                updateLabels()
                preview()
            }
            updateLabels()
            linkPitch.setOnCheckedChangeListener { _, linked ->
                pitchControls.isVisible = !linked
                if (linked) {
                    speed.value = speed.value.coerceIn(pitch.valueFrom, pitch.valueTo)
                    pitch.value = speed.value
                    preview()
                }
            }
            listOf(speed, pitch, wet, size).forEach { slider ->
                slider.accent()
                slider.addOnChangeListener { _, _, fromUser ->
                    if (fromUser && slider == speed && linkPitch.isChecked) {
                        if (speed.value in pitch.valueFrom..pitch.valueTo) pitch.value = speed.value
                        else linkPitch.isChecked = false
                    }
                    updateLabels()
                    if (fromUser && !slider.isPressed) preview()
                }
                slider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
                    override fun onStartTrackingTouch(slider: Slider) = Unit
                    override fun onStopTrackingTouch(slider: Slider) = preview()
                })
            }
            presetSlow.setOnClickListener { preset(0.85f, 0f) }
            presetFast.setOnClickListener { preset(1.2f, 0f) }
            presetRoom.setOnClickListener { preset(0.8f, 0.3f, 0.7f) }
            presetSoft.setOnClickListener { preset(0.9f, 0.2f, 0.55f) }
            presetNight.setOnClickListener { preset(0.8f, 0.35f, 0.75f) }
            presetDream.setOnClickListener { preset(0.65f, 0.5f, 0.85f) }
            resetEffects.setOnClickListener { preset(1f, 0f) }
            cancelEffects.setOnClickListener { dismiss() }
            saveEffects.setOnClickListener {
                PreferenceUtil.saveEffects(speed.value, pitch.value, wet.value, size.value, linkPitch.isChecked)
                previewing = false
                dismiss()
            }
        }
        return sheet
    }

    override fun onDismiss(dialog: DialogInterface) {
        if (previewing) {
            (MusicPlayerRemote.musicService?.playback as? RetroExoPlayer)?.setPlaybackSpeedPitch(
                PreferenceUtil.playbackSpeed, PreferenceUtil.playbackPitch
            )
            previewing = false
        }
        super.onDismiss(dialog)
    }

    companion object {
        fun newInstance() = PlaybackSpeedDialog()
    }
}
