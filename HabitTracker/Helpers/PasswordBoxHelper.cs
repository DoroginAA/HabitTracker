using System.Windows;
using System.Windows.Controls;

namespace HabitTracker.Helpers
{
    /// <summary>
    /// Хелпер для привязки PasswordBox к свойству ViewModel.
    /// WPF намеренно не позволяет привязать Password напрямую (соображения безопасности),
    /// поэтому используем присоединяемое свойство — стандартный приём MVVM.
    /// </summary>
    public static class PasswordBoxHelper
    {
        static PasswordBoxHelper()
        {
            // Ловим PasswordChanged у всех PasswordBox сразу (class handler).
            // Без этого обработчик мог никогда не навеситься: колбэк свойства
            // срабатывает только при ИЗМЕНЕНИИ значения, а старое значение пустое.
            EventManager.RegisterClassHandler(typeof(PasswordBox), PasswordBox.PasswordChangedEvent,
                new RoutedEventHandler(Password_Changed));
        }

        public static readonly DependencyProperty PasswordProperty =
            DependencyProperty.RegisterAttached(
                "Password",
                typeof(string),
                typeof(PasswordBoxHelper),
                new FrameworkPropertyMetadata(string.Empty, OnPasswordPropertyChanged));

        public static string GetPassword(DependencyObject element) => (string)element.GetValue(PasswordProperty);

        public static void SetPassword(DependencyObject element, string value) => element.SetValue(PasswordProperty, value);

        /// <summary>
        /// При изменении в ViewModel обновляем сам PasswordBox (например, при выходе из аккаунта).
        /// </summary>
        private static void OnPasswordPropertyChanged(DependencyObject d, DependencyPropertyChangedEventArgs e)
        {
            if (d is PasswordBox box)
            {
                box.Password = (string)e.NewValue;
            }
        }

        /// <summary>
        /// Пользователь ввёл пароль — отдаём значение в привязку (в ViewModel).
        /// </summary>
        private static void Password_Changed(object sender, RoutedEventArgs e)
        {
            if (sender is PasswordBox box)
            {
                SetPassword(box, box.Password);
            }
        }
    }
}