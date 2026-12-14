using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using HabitTracker.Facades;
using HabitTracker.Models;
using System;

namespace HabitTracker.ViewModels
{
    /// <summary>
    /// Модель представления окна входа/регистрации.
    /// </summary>
    public partial class LoginViewModel : ObservableObject
    {
        private readonly AppFacade _facade;

        [ObservableProperty]
        private string _email = "";

        [ObservableProperty]
        private string _password = "";

        [ObservableProperty]
        private string _confirmPassword = "";

        [ObservableProperty]
        private string _username = "";

        [ObservableProperty]
        private string _errorMessage = "";

        [ObservableProperty]
        private bool _isRegisterMode;

        /// <summary>View подписывается на это событие для закрытия окна входа.</summary>
        public event Action<User>? LoginSucceeded;

        public LoginViewModel(AppFacade facade)
        {
            _facade = facade;
        }

        /// <summary>Переключение между входом и регистрацией.</summary>
        [RelayCommand]
        private void ToggleMode()
        {
            IsRegisterMode = !IsRegisterMode;
            ErrorMessage = "";
        }

        /// <summary>Выполняет вход или регистрацию.</summary>
        [RelayCommand]
        private void Submit()
        {
            ErrorMessage = "";

            if (string.IsNullOrWhiteSpace(Email) || string.IsNullOrWhiteSpace(Password))
            {
                ErrorMessage = "Заполните email и пароль.";
                return;
            }

            if (IsRegisterMode)
            {
                if (!Email.Contains('@'))
                {
                    ErrorMessage = "Введите корректный email.";
                    return;
                }
                if (Password != ConfirmPassword)
                {
                    ErrorMessage = "Пароли не совпадают.";
                    return;
                }
                if (string.IsNullOrWhiteSpace(Username))
                {
                    ErrorMessage = "Укажите имя пользователя.";
                    return;
                }

                if (!_facade.Register(Username, Email, Password, out var newUser) || newUser == null)
                {
                    ErrorMessage = "Ошибка регистрации. Возможно, email уже используется.";
                    return;
                }

                LoginSucceeded?.Invoke(newUser);
            }
            else
            {
                var user = _facade.Login(Email, Password);
                if (user == null)
                {
                    ErrorMessage = "Неверный email или пароль.";
                    return;
                }

                LoginSucceeded?.Invoke(user);
            }
        }
    }
}